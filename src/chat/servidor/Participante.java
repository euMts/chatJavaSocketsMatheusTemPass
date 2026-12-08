package chat.servidor;

import chat.comum.CanalMensagens;
import chat.comum.Mensagem;
import chat.comum.Mensagem.Comando;
import java.io.EOFException;
import java.io.IOException;
import java.net.ProtocolException;
import java.net.Socket;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Participante implements Runnable {
    private static final Logger LOGGER = Logger.getLogger(Participante.class.getName());

    private final Socket socket;
    private final List<Participante> participantes;
    private final Set<Participante> conexoes;
    private final ExecutorService fofoqueiro;
    private CanalMensagens canal;
    private String apelido;
    private boolean fechado;

    Participante(Socket socket, List<Participante> participantes, Set<Participante> conexoes,
                 ExecutorService fofoqueiro) {
        this.socket = socket;
        this.participantes = participantes;
        this.conexoes = conexoes;
        this.fofoqueiro = fofoqueiro;
    }

    @Override
    public void run() {
        try {
            canal = new CanalMensagens(socket);
            LOGGER.fine(() -> "Streams abertos para " + socket.getRemoteSocketAddress());
            Mensagem entrada = canal.receber();
            if (entrada.comando() != Comando.ENTRAR || entrada.apelido().isBlank() || !entrada.texto().isEmpty()) {
                throw new ProtocolException("A primeira mensagem deve ser ENTRAR com um apelido");
            }
            registrar(entrada.apelido().strip());
            fofoqueiro.execute(new ServicoMensagem(participantes, new Mensagem(Comando.ENTRAR, apelido, "")));

            while (true) {
                Mensagem recebida = canal.receber();
                LOGGER.fine(() -> "Recebido " + recebida.comando() + " de " + apelido);
                if (recebida.comando() == Comando.SAIR
                        && Mensagem.MARCADOR_SAIDA.equals(recebida.texto())) {
                    fofoqueiro.submit(new ServicoMensagem(participantes,
                            new Mensagem(Comando.SAIR, apelido, Mensagem.MARCADOR_SAIDA))).get();
                    break;
                }
                if (recebida.comando() != Comando.TEXTO || recebida.texto().isBlank()
                        || Mensagem.MARCADOR_SAIDA.equals(recebida.texto())) {
                    throw new ProtocolException("Comando ou texto inválido para uma sessão ativa");
                }
                fofoqueiro.execute(new ServicoMensagem(participantes,
                        new Mensagem(Comando.TEXTO, apelido, recebida.texto())));
            }
        } catch (EOFException e) {
            if (!socket.isClosed()) {
                LOGGER.info(() -> "Conexão fechada pelo cliente " + socket.getRemoteSocketAddress());
            }
        } catch (IOException | ExecutionException | RejectedExecutionException e) {
            if (!socket.isClosed() && !fofoqueiro.isShutdown()) {
                LOGGER.log(Level.SEVERE, "Falha na sessão " + socket.getRemoteSocketAddress(), e);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            fechar();
        }
    }

    private synchronized void registrar(String novoApelido) throws IOException {
        if (fechado) {
            throw new IOException("Conexão fechada durante a entrada");
        }
        apelido = novoApelido;
        participantes.add(this);
        LOGGER.info(() -> apelido + " entrou no chat");
    }

    void enviar(Mensagem mensagem) throws IOException {
        canal.enviar(mensagem);
    }

    synchronized void fechar() {
        if (fechado) {
            return;
        }
        fechado = true;
        participantes.remove(this);
        conexoes.remove(this);
        try {
            socket.close();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Falha ao fechar o socket", e);
        }
        if (apelido != null) {
            LOGGER.info(() -> apelido + " saiu do chat");
        }
    }

    String endereco() {
        return String.valueOf(socket.getRemoteSocketAddress());
    }
}
