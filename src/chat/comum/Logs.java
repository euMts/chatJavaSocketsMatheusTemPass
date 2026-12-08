package chat.comum;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class Logs {
    public static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT);

    private Logs() {
    }

    public static void configurar() {
        Logger raiz = Logger.getLogger("");
        Level nivel = Level.INFO;
        String propriedade = System.getProperty("chat.log.level", "INFO");
        try {
            nivel = Level.parse(propriedade.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
        }
        raiz.setLevel(nivel);
        for (Handler handler : raiz.getHandlers()) {
            raiz.removeHandler(handler);
            handler.close();
        }
        ConsoleHandler console = new ConsoleHandler();
        console.setLevel(nivel);
        console.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord registro) {
                String dataHora = DATA_HORA.format(registro.getInstant().atZone(ZoneId.systemDefault()));
                String nomeNivel = registro.getLevel() == Level.SEVERE
                        ? "ERROR" : registro.getLevel().getName();
                String linha = dataHora + " " + nomeNivel + " " + formatMessage(registro)
                        + System.lineSeparator();
                if (registro.getThrown() == null) {
                    return linha;
                }
                StringWriter detalhes = new StringWriter();
                registro.getThrown().printStackTrace(new PrintWriter(detalhes));
                return linha + detalhes;
            }
        });
        raiz.addHandler(console);
    }
}
