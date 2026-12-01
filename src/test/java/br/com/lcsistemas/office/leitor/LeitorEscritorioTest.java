package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeitorEscritorioTest {

    @TempDir Path raiz;

    private static final String LINHA_USUARIO =
            "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n";
    private static final String LINHA_ASSISTENTE =
            "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:05Z\"}\n";

    @Test
    void coleta_so_o_que_e_novo_a_cada_chamada() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, LINHA_USUARIO);

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);
        Instant agora = Instant.now();

        List<EventoBruto> primeira = leitor.coletar(agora);
        assertEquals(1, primeira.size());
        assertEquals(TipoEvento.USUARIO, primeira.get(0).tipo());

        assertTrue(leitor.coletar(agora).isEmpty());

        Files.writeString(arquivo, LINHA_ASSISTENTE, StandardOpenOption.APPEND);
        List<EventoBruto> terceira = leitor.coletar(agora);
        assertEquals(1, terceira.size());
        assertEquals(TipoEvento.ASSISTENTE, terceira.get(0).tipo());
    }

    @Test
    void marca_a_origem_do_subagente() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1/subagents/agent-a7.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, LINHA_ASSISTENTE);

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);

        EventoBruto evento = leitor.coletar(Instant.now()).get(0);
        assertEquals(Origem.SUBAGENTE, evento.origem());
        assertEquals("agent-a7", evento.agenteId());
        assertEquals("agent-a7", evento.trabalhadorId());
    }

    @Test
    void subagente_sai_com_a_sessao_do_pai_mesmo_com_sessionId_diferente_na_linha()
            throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/pai-123/subagents/agent-x.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo,
                "{\"type\":\"assistant\",\"sessionId\":\"outro\","
                        + "\"timestamp\":\"2026-11-30T11:00:05Z\"}\n");

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);

        EventoBruto evento = leitor.coletar(Instant.now()).get(0);
        assertEquals("pai-123", evento.sessaoId());
        assertEquals("agent-x", evento.agenteId());
        assertEquals(Origem.SUBAGENTE, evento.origem());
    }

    @Test
    void principal_sem_sessionId_na_linha_usa_a_sessao_do_arquivo() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s9.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, "{\"type\":\"user\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n");

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);

        assertEquals("s9", leitor.coletar(Instant.now()).get(0).sessaoId());
    }

    @Test
    void arquivo_que_some_da_varredura_e_volta_retoma_sem_reentregar_o_que_ja_leu()
            throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, LINHA_USUARIO);
        Instant agora = Instant.now();
        Instant modificado = agora.minus(Duration.ofMinutes(10));
        Files.setLastModifiedTime(arquivo, java.nio.file.attribute.FileTime.from(modificado));

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofHours(1), 200);
        assertEquals(1, leitor.coletar(agora).size());

        // "agora" avanca: o arquivo sai da janela e a varredura deixa de enxerga-lo
        Instant depois = agora.plus(Duration.ofHours(2));
        assertTrue(leitor.coletar(depois).isEmpty());

        Files.writeString(arquivo, LINHA_ASSISTENTE, StandardOpenOption.APPEND);
        Files.setLastModifiedTime(arquivo, java.nio.file.attribute.FileTime.from(modificado));
        assertTrue(leitor.coletar(depois).isEmpty());

        // o arquivo volta para a janela: so a linha nova pode sair
        List<EventoBruto> retomada = leitor.coletar(agora);
        assertEquals(1, retomada.size());
        assertEquals(TipoEvento.ASSISTENTE, retomada.get(0).tipo());
        assertTrue(leitor.coletar(agora).isEmpty());
    }

    @Test
    void devolve_os_eventos_ordenados_por_momento_entre_arquivos() throws IOException {
        Path a = raiz.resolve("C--PROJETOS/a.jsonl");
        Path b = raiz.resolve("C--PROJETOS/b.jsonl");
        Files.createDirectories(a.getParent());
        Files.writeString(a, LINHA_ASSISTENTE);
        Files.writeString(b, LINHA_USUARIO);

        LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);

        List<EventoBruto> eventos = leitor.coletar(Instant.now());
        assertEquals(2, eventos.size());
        assertEquals(TipoEvento.USUARIO, eventos.get(0).tipo());
        assertEquals(TipoEvento.ASSISTENTE, eventos.get(1).tipo());
    }

    private static String linha(String tipo, String sessao, String momento) {
        String ts = momento == null ? "" : ",\"timestamp\":\"" + momento + "\"";
        return "{\"type\":\"" + tipo + "\",\"sessionId\":\"" + sessao + "\"" + ts + "}\n";
    }

    private Path criar(String relativo, String conteudo) throws IOException {
        Path arquivo = raiz.resolve(relativo);
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, conteudo);
        return arquivo;
    }

    @Test
    void linha_sem_horario_no_meio_do_arquivo_nao_passa_a_frente_da_anterior()
            throws IOException {
        criar("C--PROJETOS/s1.jsonl",
                linha("user", "s1", "2026-11-30T11:00:10Z")
                        + linha("custom-title", "s1", null)
                        + linha("assistant", "s1", "2026-11-30T11:00:20Z"));

        List<EventoBruto> eventos = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200)
                .coletar(Instant.now());

        assertEquals(List.of(TipoEvento.USUARIO, TipoEvento.TITULO, TipoEvento.ASSISTENTE),
                eventos.stream().map(EventoBruto::tipo).toList());
        assertNull(eventos.get(1).momento());
    }

    @Test
    void arquivos_intercalados_preservam_a_ordem_interna_de_cada_um() throws IOException {
        criar("C--PROJETOS/a.jsonl",
                linha("user", "a", "2026-11-30T11:00:10Z")
                        + linha("custom-title", "a", null)
                        + linha("assistant", "a", "2026-11-30T11:00:30Z")
                        + linha("agent-name", "a", null)
                        + linha("user", "a", "2026-11-30T11:00:50Z"));
        criar("C--PROJETOS/b.jsonl",
                linha("user", "b", "2026-11-30T11:00:20Z")
                        + linha("ai-title", "b", null)
                        + linha("assistant", "b", "2026-11-30T11:00:40Z")
                        + linha("custom-title", "b", null));

        List<EventoBruto> eventos = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200)
                .coletar(Instant.now());

        assertEquals(9, eventos.size());
        List<TipoEvento> deA = eventos.stream().filter(e -> "a".equals(e.sessaoId()))
                .map(EventoBruto::tipo).toList();
        List<TipoEvento> deB = eventos.stream().filter(e -> "b".equals(e.sessaoId()))
                .map(EventoBruto::tipo).toList();
        assertEquals(List.of(TipoEvento.USUARIO, TipoEvento.TITULO, TipoEvento.ASSISTENTE,
                TipoEvento.TITULO, TipoEvento.USUARIO), deA);
        assertEquals(List.of(TipoEvento.USUARIO, TipoEvento.TITULO, TipoEvento.ASSISTENTE,
                TipoEvento.TITULO), deB);
        // e os arquivos de fato se intercalam: o primeiro de b sai antes do ultimo de a
        assertTrue(eventos.indexOf(eventos.stream().filter(e -> "b".equals(e.sessaoId()))
                .findFirst().get()) < 8);
    }

    @Test
    void arquivo_que_comeca_sem_horario_entrega_essa_linha_primeiro() throws IOException {
        criar("C--PROJETOS/s1.jsonl",
                linha("custom-title", "s1", null)
                        + linha("user", "s1", "2026-11-30T11:00:10Z"));
        criar("C--PROJETOS/s2.jsonl", linha("assistant", "s2", "2026-11-30T11:00:05Z"));

        List<EventoBruto> eventos = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200)
                .coletar(Instant.now());

        assertEquals(TipoEvento.TITULO, eventos.get(0).tipo());
        assertEquals(3, eventos.size());
    }

    @Test
    void ultimasLinhas_corta_o_historico_na_primeira_coleta() throws IOException {
        StringBuilder conteudo = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            conteudo.append(linha("user", "s1", "2026-11-30T11:00:0" + i + "Z"));
        }
        criar("C--PROJETOS/s1.jsonl", conteudo.toString());

        List<EventoBruto> eventos = new LeitorEscritorio(raiz, Duration.ofDays(3650), 2)
                .coletar(Instant.now());

        assertEquals(2, eventos.size());
        assertEquals(Instant.parse("2026-11-30T11:00:04Z"), eventos.get(0).momento());
        assertEquals(Instant.parse("2026-11-30T11:00:05Z"), eventos.get(1).momento());
    }

    @Test
    void ultimasLinhas_negativo_e_rejeitado_no_construtor() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new LeitorEscritorio(raiz, Duration.ofDays(1), -1));
        assertTrue(e.getMessage().contains("-1"));
    }

    /** Nega a leitura do arquivo (ACL no Windows, permissoes POSIX no resto). */
    private static void negarLeitura(Path arquivo) throws IOException {
        var acl = Files.getFileAttributeView(arquivo, java.nio.file.attribute.AclFileAttributeView.class);
        if (acl != null) {
            var negar = java.nio.file.attribute.AclEntry.newBuilder()
                    .setType(java.nio.file.attribute.AclEntryType.DENY)
                    .setPrincipal(acl.getOwner())
                    .setPermissions(java.nio.file.attribute.AclEntryPermission.READ_DATA)
                    .build();
            var entradas = new java.util.ArrayList<>(acl.getAcl());
            entradas.add(0, negar);
            acl.setAcl(entradas);
        } else {
            Files.setPosixFilePermissions(arquivo, java.util.Set.of());
        }
    }

    @Test
    void fonte_ilegivel_nao_impede_a_entrega_dos_eventos_das_outras() throws IOException {
        Path quebrado = criar("C--PROJETOS/quebrado.jsonl", LINHA_ASSISTENTE);
        criar("C--PROJETOS/bom.jsonl", LINHA_USUARIO);
        negarLeitura(quebrado);
        try {
            // so vale se o SO realmente impede a abertura (ex.: root ignora permissoes)
            boolean abriu;
            try (var ignorado = Files.newInputStream(quebrado)) {
                abriu = true;
            } catch (IOException esperado) {
                abriu = false;
            }
            org.junit.jupiter.api.Assumptions.assumeFalse(abriu, "SO nao negou a leitura");

            long antes = DescobridorSessoes.falhasAcumuladas();
            LeitorEscritorio leitor = new LeitorEscritorio(raiz, Duration.ofDays(3650), 200);

            List<EventoBruto> eventos = leitor.coletar(Instant.now());

            assertEquals(1, eventos.size());
            assertEquals(TipoEvento.USUARIO, eventos.get(0).tipo());
            assertTrue(DescobridorSessoes.falhasAcumuladas() > antes,
                    "a falha de abertura deve deixar rastro");

            // segue isolado nos ciclos seguintes (a abertura e retentada sem derrubar a coleta)
            Files.writeString(raiz.resolve("C--PROJETOS/bom.jsonl"), LINHA_ASSISTENTE,
                    StandardOpenOption.APPEND);
            assertEquals(1, leitor.coletar(Instant.now()).size());
        } finally {
            var acl = Files.getFileAttributeView(quebrado,
                    java.nio.file.attribute.AclFileAttributeView.class);
            if (acl != null) {
                var limpas = new java.util.ArrayList<>(acl.getAcl());
                limpas.removeIf(e -> e.type() == java.nio.file.attribute.AclEntryType.DENY);
                acl.setAcl(limpas);
            } else {
                Files.setPosixFilePermissions(quebrado,
                        java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
            }
        }
    }
}
