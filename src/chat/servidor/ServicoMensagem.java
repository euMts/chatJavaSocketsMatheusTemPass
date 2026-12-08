package chat.servidor;

import chat.comum.Mensagem;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ServicoMensagem implements Runnable {
    private static final Logger LOGGER = Logger.getLogger(ServicoMensagem.class.getName());

    private final List<Participante> participantes;
    private final Mensagem mensagem;

    ServicoMensagem(List<Participante> participantes, Mensagem mensagem) {
        this.participantes = participantes;
        this.mensagem = mensagem;
    }

    @Override
    public void run() {
        for (Participante participante : participantes) {
            try {
                participante.enviar(mensagem);
            } catch (IOException e) {
                LOGGER.log(Level.SEVERE, "Falha ao enviar para " + participante.endereco(), e);
                participante.fechar();
            }
        }
        String texto = switch (mensagem.comando()) {
            case ENTRAR -> "entrou no chat";
            case SAIR -> "saiu do chat";
            case TEXTO -> mensagem.texto();
        };
        LOGGER.fine(() -> "(" + mensagem.apelido() + ") - " + texto);
    }
}
