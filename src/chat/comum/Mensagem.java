package chat.comum;

import java.io.Serializable;

public record Mensagem(Comando comando, String apelido, String texto) implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final String MARCADOR_SAIDA = "##sair##";

    public enum Comando {
        ENTRAR, SAIR, TEXTO
    }
}
