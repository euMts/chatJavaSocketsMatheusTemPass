package chat.comum;

import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ProtocolException;
import java.net.Socket;

public final class CanalMensagens {
    private final ObjectOutputStream saida;
    private final ObjectInputStream entrada;

    public CanalMensagens(Socket socket) throws IOException {
        saida = new ObjectOutputStream(socket.getOutputStream());
        saida.flush();
        entrada = new ObjectInputStream(socket.getInputStream());
        entrada.setObjectInputFilter(CanalMensagens::filtrarClasse);
    }

    public void enviar(Mensagem mensagem) throws IOException {
        saida.writeObject(mensagem);
        saida.reset();
        saida.flush();
    }

    public Mensagem receber() throws IOException {
        try {
            if (entrada.readObject() instanceof Mensagem mensagem
                    && mensagem.comando() != null
                    && mensagem.apelido() != null
                    && mensagem.texto() != null) {
                return mensagem;
            }
            throw new ProtocolException("Mensagem inválida");
        } catch (ClassNotFoundException e) {
            throw new IOException("Classe desconhecida no stream de mensagens", e);
        }
    }

    private static ObjectInputFilter.Status filtrarClasse(ObjectInputFilter.FilterInfo info) {
        Class<?> classe = info.serialClass();
        if (info.depth() > 4) {
            return ObjectInputFilter.Status.REJECTED;
        }
        if (classe == null || classe == Mensagem.class || classe == Mensagem.Comando.class
                || classe == Enum.class || classe == String.class) {
            return ObjectInputFilter.Status.ALLOWED;
        }
        return ObjectInputFilter.Status.REJECTED;
    }
}
