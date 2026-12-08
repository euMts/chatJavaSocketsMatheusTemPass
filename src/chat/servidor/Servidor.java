package chat.servidor;

import chat.comum.Logs;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Servidor {
    private static final Logger LOGGER = Logger.getLogger(Servidor.class.getName());
    private static final int PORTA = 50123;
    private static final int TAMANHO_POOL = 5;

    public static void main(String[] args) {
        Logs.configurar();
        List<Participante> participantes = new CopyOnWriteArrayList<>();
        Set<Participante> conexoes = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(TAMANHO_POOL);
        ExecutorService fofoqueiro = Executors.newSingleThreadExecutor(
                tarefa -> new Thread(tarefa, "fofoqueiro"));

        try (ServerSocket escuta = new ServerSocket(PORTA)) {
            Thread encerramento = new Thread(() -> {
                fecharEscuta(escuta);
                encerrar(pool, fofoqueiro, conexoes);
                LOGGER.info("Servidor encerrado");
            }, "encerramento-servidor");
            Runtime.getRuntime().addShutdownHook(encerramento);
            LOGGER.info(() -> "Servidor escutando na porta " + PORTA + " com " + TAMANHO_POOL + " threads");
            try {
                while (!escuta.isClosed()) {
                    Socket socket = escuta.accept();
                    Participante participante = new Participante(socket, participantes, conexoes, fofoqueiro);
                    conexoes.add(participante);
                    try {
                        pool.execute(participante);
                        LOGGER.info(() -> "Conexão aceita de " + socket.getRemoteSocketAddress());
                    } catch (RejectedExecutionException e) {
                        participante.fechar();
                        if (!escuta.isClosed()) {
                            throw e;
                        }
                    }
                }
            } catch (IOException e) {
                if (!escuta.isClosed()) {
                    throw e;
                }
            }
        } catch (IOException | RejectedExecutionException e) {
            LOGGER.log(Level.SEVERE, "Falha no servidor na porta " + PORTA, e);
        } finally {
            encerrar(pool, fofoqueiro, conexoes);
        }
    }

    private static void fecharEscuta(ServerSocket escuta) {
        try {
            escuta.close();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Falha ao fechar a escuta do servidor", e);
        }
    }

    private static void encerrar(ExecutorService pool, ExecutorService fofoqueiro,
                                 Set<Participante> conexoes) {
        pool.shutdownNow();
        conexoes.forEach(Participante::fechar);
        fofoqueiro.shutdownNow();
    }
}
