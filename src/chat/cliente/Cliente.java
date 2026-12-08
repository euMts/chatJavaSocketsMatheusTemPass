package chat.cliente;

import chat.comum.CanalMensagens;
import chat.comum.Logs;
import chat.comum.Mensagem;
import chat.comum.Mensagem.Comando;
import java.awt.BorderLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

public final class Cliente {
    private static final Logger LOGGER = Logger.getLogger(Cliente.class.getName());
    private static final int PORTA = 50123;
    private static final int LIMITE_ESPERA_MS = 3000;

    private final String ip;
    private final String apelido;
    private final Socket socket = new Socket();
    private final ExecutorService escritor = Executors.newSingleThreadExecutor(
            tarefa -> new Thread(tarefa, "escrita-cliente"));

    private final JFrame janela;
    private final JTextArea historico = new JTextArea(17, 48);
    private final JTextArea composicao = new JTextArea(4, 32);
    private final JButton enviar = new JButton("Send");
    private final JLabel estado = new JLabel("Conectando…");
    private final Timer limiteSaida;
    private CanalMensagens canal;
    private boolean encerrando;
    private boolean conexaoTerminada;
    private boolean janelaFechada;

    private Cliente(String ip, String apelido) {
        this.ip = ip;
        this.apelido = apelido;
        janela = new JFrame("Chat — " + apelido);
        limiteSaida = new Timer(LIMITE_ESPERA_MS, evento -> fecharJanela());
        limiteSaida.setRepeats(false);
    }

    public static void main(String[] args) {
        Logs.configurar();
        if (args.length != 2 || args[0].isBlank() || args[1].isBlank()) {
            LOGGER.severe("Uso: java -jar Cliente.jar <IP do servidor> <apelido>");
            return;
        }
        SwingUtilities.invokeLater(() -> new Cliente(args[0].strip(), args[1].strip()).iniciar());
    }

    private void iniciar() {
        historico.setEditable(false);
        historico.setLineWrap(true);
        historico.setWrapStyleWord(true);
        composicao.setLineWrap(true);
        composicao.setWrapStyleWord(true);
        habilitarEnvio(false);
        enviar.addActionListener(evento -> enviarTexto());

        JPanel entrada = new JPanel(new BorderLayout(8, 0));
        entrada.add(new JScrollPane(composicao), BorderLayout.CENTER);
        JPanel botoes = new JPanel();
        botoes.add(enviar);
        entrada.add(botoes, BorderLayout.EAST);

        JPanel rodape = new JPanel(new BorderLayout(0, 6));
        rodape.add(entrada, BorderLayout.CENTER);
        rodape.add(estado, BorderLayout.SOUTH);

        JPanel conteudo = new JPanel(new BorderLayout(0, 8));
        conteudo.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        conteudo.add(new JScrollPane(historico), BorderLayout.CENTER);
        conteudo.add(rodape, BorderLayout.SOUTH);
        janela.setContentPane(conteudo);
        janela.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        janela.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evento) {
                solicitarSaida();
            }
        });
        janela.pack();
        janela.setLocationByPlatform(true);
        janela.setVisible(true);

        new Thread(this::conectarELer, "leitura-cliente").start();
    }

    private void conectarELer() {
        String mensagemFinal = "Conexão encerrada.";
        try {
            LOGGER.info(() -> "Conectando a " + ip + ":" + PORTA);
            socket.connect(new InetSocketAddress(ip, PORTA), LIMITE_ESPERA_MS);
            CanalMensagens canalConectado = new CanalMensagens(socket);
            SwingUtilities.invokeLater(() -> conexaoAberta(canalConectado));
            while (!socket.isClosed()) {
                Mensagem mensagem = canalConectado.receber();
                LOGGER.fine(() -> "Recebido " + mensagem.comando() + " de " + mensagem.apelido());
                String horario = Logs.DATA_HORA.format(LocalDateTime.now());
                SwingUtilities.invokeLater(() -> exibir(mensagem, horario));
            }
        } catch (EOFException e) {
            LOGGER.info("Servidor encerrou a conexão");
        } catch (IOException e) {
            if (!socket.isClosed()) {
                mensagemFinal = "Falha na comunicação com o servidor.";
                LOGGER.log(Level.SEVERE, mensagemFinal, e);
            }
        } finally {
            fecharSocket();
            String estadoFinal = mensagemFinal;
            SwingUtilities.invokeLater(() -> conexaoFechada(estadoFinal));
        }
    }

    private void conexaoAberta(CanalMensagens canalConectado) {
        if (socket.isClosed()) {
            return;
        }
        canal = canalConectado;
        enfileirar(new Mensagem(Comando.ENTRAR, apelido, ""));
        LOGGER.info(() -> "Conexão estabelecida para " + apelido);
        if (encerrando) {
            enviarSaida();
        } else {
            estado.setText("Conectado a " + ip);
            habilitarEnvio(true);
            composicao.requestFocusInWindow();
        }
    }

    private void enviarTexto() {
        String texto = composicao.getText();
        if (encerrando || conexaoTerminada || canal == null || texto.isBlank()) {
            return;
        }
        if (Mensagem.MARCADOR_SAIDA.equals(texto)) {
            solicitarSaida();
            return;
        }
        enfileirar(new Mensagem(Comando.TEXTO, apelido, texto));
        composicao.setText("");
        composicao.requestFocusInWindow();
    }

    private void solicitarSaida() {
        if (encerrando) {
            return;
        }
        if (conexaoTerminada) {
            fecharJanela();
            return;
        }
        encerrando = true;
        habilitarEnvio(false);
        estado.setText("Encerrando a conexão…");
        limiteSaida.start();
        if (canal != null) {
            enviarSaida();
        }
    }

    private void enviarSaida() {
        enfileirar(new Mensagem(Comando.SAIR, apelido, Mensagem.MARCADOR_SAIDA));
    }

    private void enfileirar(Mensagem mensagem) {
        CanalMensagens conexao = canal;
        escritor.execute(() -> {
            try {
                conexao.enviar(mensagem);
                LOGGER.fine(() -> "Enviado " + mensagem.comando());
                if (mensagem.comando() == Comando.SAIR) {
                    socket.shutdownOutput();
                }
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    LOGGER.log(Level.SEVERE, "Falha ao enviar " + mensagem.comando(), e);
                    SwingUtilities.invokeLater(() -> conexaoFechada("Falha ao enviar ao servidor."));
                    fecharSocket();
                }
            }
        });
    }

    private void exibir(Mensagem mensagem, String horario) {
        String texto = switch (mensagem.comando()) {
            case ENTRAR -> "entrou no chat";
            case SAIR -> "saiu do chat";
            case TEXTO -> mensagem.texto();
        };
        historico.append(horario + " (" + mensagem.apelido() + ") - " + texto + "\n");
        historico.setCaretPosition(historico.getDocument().getLength());
    }

    private void conexaoFechada(String mensagem) {
        if (conexaoTerminada) {
            return;
        }
        conexaoTerminada = true;
        escritor.shutdownNow();
        habilitarEnvio(false);
        if (encerrando) {
            fecharJanela();
        } else {
            estado.setText(mensagem);
        }
    }

    private void habilitarEnvio(boolean habilitado) {
        composicao.setEnabled(habilitado);
        enviar.setEnabled(habilitado);
    }

    private void fecharJanela() {
        if (janelaFechada) {
            return;
        }
        janelaFechada = true;
        limiteSaida.stop();
        escritor.shutdownNow();
        fecharSocket();
        janela.dispose();
        LOGGER.info("Cliente encerrado");
    }

    private void fecharSocket() {
        try {
            socket.close();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Falha ao fechar a conexão", e);
        }
    }
}
