import br.com.lcsistemas.office.leitor.DescobridorSessoes;
import br.com.lcsistemas.office.leitor.FonteSessao;
import br.com.lcsistemas.office.leitor.Origem;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Sonda somente-leitura: roda a descoberta contra a pasta real do usuario. */
public final class SondaReal {

    public static void main(String[] args) {
        Path raiz = Path.of(System.getProperty("user.home"), ".claude", "projects");
        Instant agora = Instant.now();

        for (int dias : new int[] {1, 7, 3650}) {
            long inicio = System.nanoTime();
            List<FonteSessao> fontes =
                    DescobridorSessoes.descobrir(raiz, Duration.ofDays(dias), agora);
            long ms = (System.nanoTime() - inicio) / 1_000_000;

            long principais = fontes.stream().filter(f -> f.origem() == Origem.PRINCIPAL).count();
            long subagentes = fontes.stream().filter(f -> f.origem() == Origem.SUBAGENTE).count();
            long projetos = fontes.stream().map(FonteSessao::projeto).distinct().count();

            System.out.printf(
                    "janela=%4dd  total=%4d  principais=%4d  subagentes=%4d  projetos=%2d  tempo=%4dms%n",
                    dias, fontes.size(), principais, subagentes, projetos, ms);
        }

        List<FonteSessao> tudo = DescobridorSessoes.descobrir(raiz, Duration.ofDays(3650), agora);

        System.out.println("\nArquivos por projeto:");
        Map<String, Long> porProjeto = new TreeMap<>(tudo.stream()
                .collect(Collectors.groupingBy(FonteSessao::projeto, Collectors.counting())));
        porProjeto.forEach((projeto, qtd) -> System.out.printf("  %-55s %4d%n", projeto, qtd));

        System.out.println("\nChaves duplicadas (deveria ser 0): "
                + (tudo.size() - tudo.stream().map(FonteSessao::chave).distinct().count()));

        System.out.println("\nAmostra de subagentes:");
        tudo.stream().filter(f -> f.origem() == Origem.SUBAGENTE).limit(3).forEach(f ->
                System.out.printf("  projeto=%s sessao=%s agente=%s%n",
                        f.projeto(), f.sessaoId(), f.agenteId()));

        System.out.println("\nAmostra de principais:");
        tudo.stream().filter(f -> f.origem() == Origem.PRINCIPAL).limit(3).forEach(f ->
                System.out.printf("  projeto=%s sessao=%s agente=%s%n",
                        f.projeto(), f.sessaoId(), f.agenteId()));
    }
}
