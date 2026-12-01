import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.TipoEvento;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Sonda somente-leitura: roda o modulo leitor inteiro contra a pasta real. */
public final class SondaLeitor {

    public static void main(String[] args) throws Exception {
        Path raiz = Path.of(System.getProperty("user.home"), ".claude", "projects");
        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofHours(24), 200);

        long t0 = System.nanoTime();
        List<EventoBruto> primeira = leitor.coletar(Instant.now());
        long ms1 = (System.nanoTime() - t0) / 1_000_000;

        long t1 = System.nanoTime();
        List<EventoBruto> segunda = leitor.coletar(Instant.now());
        long ms2 = (System.nanoTime() - t1) / 1_000_000;

        System.out.printf("1a coleta: %d eventos em %d ms%n", primeira.size(), ms1);
        System.out.printf("2a coleta: %d eventos em %d ms  (deve ser ~0)%n", segunda.size(), ms2);

        System.out.println("\nEventos por tipo (1a coleta):");
        Map<TipoEvento, Long> porTipo = new TreeMap<>(primeira.stream()
                .collect(Collectors.groupingBy(EventoBruto::tipo, Collectors.counting())));
        porTipo.forEach((tipo, qtd) -> System.out.printf("  %-20s %5d%n", tipo, qtd));

        long principais = primeira.stream().filter(e -> e.origem() == Origem.PRINCIPAL).count();
        long subs = primeira.stream().filter(e -> e.origem() == Origem.SUBAGENTE).count();
        System.out.printf("%nPrincipal=%d  Subagente=%d%n", principais, subs);

        System.out.println("\nSessoes distintas: "
                + primeira.stream().map(EventoBruto::sessaoId).distinct().count());
        System.out.println("Trabalhadores distintos: "
                + primeira.stream().map(EventoBruto::trabalhadorId).distinct().count());
        System.out.println("Eventos sem sessaoId (nao deveria haver): "
                + primeira.stream().filter(e -> e.sessaoId() == null).count());
        System.out.println("Eventos sem momento: "
                + primeira.stream().filter(e -> e.momento() == null).count());

        System.out.println("\nOrdem cronologica respeitada? "
                + estaOrdenado(primeira));

        System.out.println("\nUltimos 5 eventos (o mais recente por ultimo):");
        primeira.stream().skip(Math.max(0, primeira.size() - 5)).forEach(e ->
                System.out.printf("  %s  %-12s %-10s sessao=%.8s%n",
                        e.momento(), e.tipo(), e.origem(), e.sessaoId()));
    }

    private static boolean estaOrdenado(List<EventoBruto> eventos) {
        Instant anterior = null;
        for (EventoBruto evento : eventos) {
            if (evento.momento() == null) {
                continue;
            }
            if (anterior != null && evento.momento().isBefore(anterior)) {
                return false;
            }
            anterior = evento.momento();
        }
        return true;
    }
}
