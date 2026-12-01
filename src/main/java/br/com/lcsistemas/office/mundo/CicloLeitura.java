package br.com.lcsistemas.office.mundo;

import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Lê, aplica e publica em intervalo fixo, fora da thread de render. */
public final class CicloLeitura {

    private static final Logger LOG = Logger.getLogger(CicloLeitura.class.getName());

    private final LeitorEscritorio leitor;
    private final Mundo mundo;
    private final PublicadorMundo publicador;
    private ScheduledExecutorService executor;

    public CicloLeitura(LeitorEscritorio leitor, Mundo mundo, PublicadorMundo publicador) {
        this.leitor = Objects.requireNonNull(leitor, "leitor nao pode ser nulo");
        this.mundo = Objects.requireNonNull(mundo, "mundo nao pode ser nulo");
        this.publicador = Objects.requireNonNull(publicador, "publicador nao pode ser nulo");
    }

    public synchronized void tick(Instant agora) {
        Objects.requireNonNull(agora, "agora nao pode ser nulo");
        mundo.aplicar(leitor.coletar(agora));
        mundo.avancarRelogio(agora);
        publicador.publicar(mundo.retrato());
    }

    public synchronized void iniciar(Duration intervalo) {
        Objects.requireNonNull(intervalo, "intervalo nao pode ser nulo");
        if (intervalo.isZero() || intervalo.isNegative()) {
            throw new IllegalArgumentException("intervalo deve ser positivo: " + intervalo);
        }
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, "lc-office-leitor");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(
                () -> {
                    try {
                        tick(Instant.now());
                    } catch (RuntimeException e) {
                        LOG.log(Level.WARNING, "Falha no ciclo de leitura", e);
                    }
                },
                0, intervalo.toMillis(), TimeUnit.MILLISECONDS);
    }

    public synchronized void parar() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
