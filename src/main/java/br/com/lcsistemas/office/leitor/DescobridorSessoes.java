package br.com.lcsistemas.office.leitor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** Varre a pasta de projetos do Claude Code e lista os arquivos dentro da janela de tempo. */
public final class DescobridorSessoes {

    private static final Logger LOG = Logger.getLogger(DescobridorSessoes.class.getName());
    private static final String EXTENSAO = ".jsonl";
    private static final String PASTA_SUBAGENTES = "subagents";

    /** Caminhos com falha ja relatados no log, para nao repetir a mesma linha a cada ciclo. */
    private static final Set<Path> RELATADOS = ConcurrentHashMap.newKeySet();

    private static final AtomicLong FALHAS = new AtomicLong();

    private DescobridorSessoes() {
    }

    /** Arquivo candidato com o timestamp lido uma unica vez. */
    private record Candidato(Path arquivo, Instant modificadoEm) {
    }

    /**
     * Total de falhas de leitura vistas desde o inicio do processo (a cada ocorrencia, mesmo
     * quando o log nao repete a linha). E estado global de diagnostico, nao de dominio: serve
     * para a interface sinalizar "nao consegui ler", e nunca para decisoes de negocio.
     */
    public static long falhasAcumuladas() {
        return FALHAS.get();
    }

    /**
     * Lista os arquivos .jsonl modificados estritamente depois de {@code agora - janela}
     * (arquivo exatamente no limite e excluido).
     *
     * <p>Contrato de resiliencia: este metodo nunca lanca por causa de um projeto, pasta de
     * sessao ou arquivo problematico. Cada falha e registrada (WARNING, uma vez por caminho),
     * contada em {@link #falhasAcumuladas()} e a varredura segue com o restante. Raiz
     * inexistente ou ilegivel devolve lista vazia.
     *
     * <p>Um subagente dentro da janela e listado mesmo que a sessao principal dele esteja fora
     * dela. Isso e intencional: o subagente ainda esta ativo.
     */
    public static List<FonteSessao> descobrir(Path raiz, Duration janela, Instant agora) {
        if (!Files.isDirectory(raiz)) {
            return List.of();
        }
        Instant corte = agora.minus(janela);
        List<FonteSessao> fontes = new ArrayList<>();
        for (Path projeto : listar(raiz, true)) {
            fontes.addAll(principaisDe(projeto, corte));
            fontes.addAll(subagentesDe(projeto, corte));
        }
        return List.copyOf(fontes);
    }

    private static List<FonteSessao> principaisDe(Path projeto, Instant corte) {
        String nomeProjeto = projeto.getFileName().toString();
        List<FonteSessao> fontes = new ArrayList<>();
        for (Candidato c : jsonlRecentes(projeto, corte)) {
            fontes.add(new FonteSessao(
                    c.arquivo(), nomeProjeto, semExtensao(c.arquivo()),
                    Origem.PRINCIPAL, null, c.modificadoEm()));
        }
        return fontes;
    }

    private static List<FonteSessao> subagentesDe(Path projeto, Instant corte) {
        String nomeProjeto = projeto.getFileName().toString();
        List<FonteSessao> fontes = new ArrayList<>();
        for (Path pastaSessao : listar(projeto, true)) {
            Path subagentes = pastaSessao.resolve(PASTA_SUBAGENTES);
            if (!Files.isDirectory(subagentes)) {
                continue;
            }
            for (Candidato c : jsonlRecentes(subagentes, corte)) {
                fontes.add(new FonteSessao(
                        c.arquivo(), nomeProjeto, pastaSessao.getFileName().toString(),
                        Origem.SUBAGENTE, semExtensao(c.arquivo()), c.modificadoEm()));
            }
        }
        return fontes;
    }

    /** Arquivos .jsonl da pasta dentro da janela, com o timestamp lido uma unica vez. */
    private static List<Candidato> jsonlRecentes(Path pasta, Instant corte) {
        List<Candidato> candidatos = new ArrayList<>();
        for (Path arquivo : listar(pasta, false)) {
            if (!arquivo.getFileName().toString().endsWith(EXTENSAO)) {
                continue;
            }
            try {
                BasicFileAttributes atributos =
                        Files.readAttributes(arquivo, BasicFileAttributes.class);
                Instant modificadoEm = atributos.lastModifiedTime().toInstant();
                if (atributos.isRegularFile() && modificadoEm.isAfter(corte)) {
                    candidatos.add(new Candidato(arquivo, modificadoEm));
                }
                perdoar(arquivo);
            } catch (IOException | UncheckedIOException e) {
                registrarFalha(arquivo, e);
            }
        }
        return candidatos;
    }

    /** Lista pastas (ou arquivos) de um diretorio; falha vira lista vazia, registrada. */
    private static List<Path> listar(Path pasta, boolean soDiretorios) {
        try (Stream<Path> filhos = Files.list(pasta)) {
            List<Path> resultado = filhos
                    .filter(p -> soDiretorios == Files.isDirectory(p))
                    .toList();
            perdoar(pasta);
            return resultado;
        } catch (IOException | UncheckedIOException e) {
            registrarFalha(pasta, e);
            return List.of();
        }
    }

    /** Registra a falha: conta sempre, loga so na primeira vez por caminho. */
    static void registrarFalha(Path caminho, Exception causa) {
        FALHAS.incrementAndGet();
        if (RELATADOS.add(caminho)) {
            LOG.log(Level.WARNING, "Nao foi possivel ler " + caminho, causa);
        }
    }

    /** Caminho voltou a funcionar: uma falha futura sera relatada de novo. */
    private static void perdoar(Path caminho) {
        RELATADOS.remove(caminho);
    }

    private static String semExtensao(Path arquivo) {
        String nome = arquivo.getFileName().toString();
        return nome.substring(0, nome.length() - EXTENSAO.length());
    }
}
