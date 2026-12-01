package br.com.lcsistemas.office.mundo;

import static org.junit.jupiter.api.Assertions.*;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.ParserLinha;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegrasAtividadeTest {

    private final ParserLinha parser = new ParserLinha();

    private EventoBruto evento(String json) {
        return parser.analisar(json, "C--PROJETOS", Origem.PRINCIPAL, null).orElseThrow();
    }

    private String assistenteComFerramenta(String nome) {
        return "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"" + nome
                + "\",\"input\":{}}]}}";
    }

    @Test
    void bash_vira_rodando_comando() {
        RegrasAtividade.Leitura leitura =
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Bash"))).orElseThrow();

        assertEquals(Atividade.RODANDO_COMANDO, leitura.atividade());
        assertEquals("Bash", leitura.falaReal());
    }

    @Test
    void powershell_vira_rodando_comando() {
        RegrasAtividade.Leitura leitura =
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("PowerShell"))).orElseThrow();

        assertEquals(Atividade.RODANDO_COMANDO, leitura.atividade());
    }

    @Test
    void read_vira_lendo() {
        assertEquals(Atividade.LENDO,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Read")))
                        .orElseThrow().atividade());
    }

    @Test
    void grep_e_glob_viram_lendo() {
        assertEquals(Atividade.LENDO,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Grep")))
                        .orElseThrow().atividade());
        assertEquals(Atividade.LENDO,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Glob")))
                        .orElseThrow().atividade());
    }

    @Test
    void edit_vira_escrevendo() {
        assertEquals(Atividade.ESCREVENDO,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("Edit")))
                        .orElseThrow().atividade());
    }

    @Test
    void write_com_file_path_mostra_caminho_no_balao() {
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Write\","
                + "\"input\":{\"file_path\":\"src/Main.java\"}}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.ESCREVENDO, leitura.atividade());
        assertEquals("Write: src/Main.java", leitura.falaReal());
    }

    @Test
    void ferramenta_com_description_mostra_descricao_no_balao() {
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Bash\","
                + "\"input\":{\"description\":\"Rodar testes\"}}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals("Bash: Rodar testes", leitura.falaReal());
    }

    @Test
    void ferramenta_de_navegador_vira_telefone() {
        assertEquals(Atividade.NO_TELEFONE,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("WebFetch")))
                        .orElseThrow().atividade());
        assertEquals(Atividade.NO_TELEFONE,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("WebSearch")))
                        .orElseThrow().atividade());
        assertEquals(Atividade.NO_TELEFONE,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("mcp__Claude_Browser__navigate")))
                        .orElseThrow().atividade());
        assertEquals(Atividade.NO_TELEFONE,
                RegrasAtividade.interpretar(evento(assistenteComFerramenta("mcp__claude-in-chrome__click")))
                        .orElseThrow().atividade());
    }

    @Test
    void agent_despacha_subagente_com_o_briefing_no_balao() {
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Agent\",\"id\":\"t1\","
                + "\"input\":{\"description\":\"Ler repo\",\"subagent_type\":\"web-fetch\"}}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.DESPACHANDO, leitura.atividade());
        assertEquals("web-fetch", leitura.subagenteDespachado());
        assertTrue(leitura.falaReal().contains("Ler repo"));
    }

    @Test
    void texto_do_assistente_vira_fala_real_cortada() {
        String longo = "a".repeat(400);
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"text\",\"text\":\"" + longo + "\"}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.FALANDO, leitura.atividade());
        assertEquals(RegrasAtividade.LIMITE_FALA + 1, leitura.falaReal().length());
        assertTrue(leitura.falaReal().endsWith("…"));
    }

    @Test
    void corte_de_fala_nao_quebra_par_substituto_utf16() {
        String prefixo = "a".repeat(RegrasAtividade.LIMITE_FALA - 1);
        String comEmojiNaFronteira = prefixo + "🚀fim";
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"text\",\"text\":\"" + comEmojiNaFronteira + "\"}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(prefixo + "…", leitura.falaReal());
        assertFalse(Character.isHighSurrogate(
                leitura.falaReal().charAt(leitura.falaReal().length() - 2)));
    }

    @Test
    void thinking_vira_pensando_sem_texto() {
        String json = "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                + "\"message\":{\"content\":[{\"type\":\"thinking\",\"thinking\":\"segredo\"}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.PENSANDO, leitura.atividade());
        assertNull(leitura.falaReal());
    }

    @Test
    void usuario_com_texto_e_fila_viram_esperando() {
        RegrasAtividade.Leitura usuarioTexto = RegrasAtividade.interpretar(evento(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"message\":{\"content\":\"corrigir bug\"}}"))
                .orElseThrow();
        assertEquals(Atividade.ESPERANDO, usuarioTexto.atividade());
        assertEquals("corrigir bug", usuarioTexto.falaReal());

        RegrasAtividade.Leitura usuarioLista = RegrasAtividade.interpretar(evento(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"message\":{\"content\":[{\"type\":\"text\",\"text\":\"outra\"}]}}"))
                .orElseThrow();
        assertEquals(Atividade.ESPERANDO, usuarioLista.atividade());
        assertEquals("outra", usuarioLista.falaReal());

        RegrasAtividade.Leitura fila = RegrasAtividade.interpretar(evento(
                "{\"type\":\"queue-operation\",\"sessionId\":\"s1\",\"content\":\"proximo passo\"}"))
                .orElseThrow();
        assertEquals(Atividade.ESPERANDO, fila.atividade());
        assertEquals("proximo passo", fila.falaReal());
    }

    @Test
    void usuario_com_apenas_tool_result_vira_pensando_sem_sobrescrever_fala() {
        String json = "{\"type\":\"user\",\"sessionId\":\"s1\",\"message\":{\"content\":["
                + "{\"type\":\"tool_result\",\"tool_use_id\":\"t1\",\"content\":\"ok\"}]}}";

        RegrasAtividade.Leitura leitura = RegrasAtividade.interpretar(evento(json)).orElseThrow();

        assertEquals(Atividade.PENSANDO, leitura.atividade());
        assertNull(leitura.falaReal());
    }

    @Test
    void tipo_desconhecido_e_assistente_sem_conteudo_nao_produzem_leitura() {
        assertTrue(RegrasAtividade.interpretar(
                evento("{\"type\":\"atis-latch\",\"sessionId\":\"s1\"}")).isEmpty());
        assertTrue(RegrasAtividade.interpretar(
                evento("{\"type\":\"assistant\",\"sessionId\":\"s1\",\"message\":{}}")).isEmpty());
    }

    @Test
    void fala_expira_apos_duracao() {
        Instant t0 = Instant.parse("2026-11-30T11:00:00Z");
        Fala fala = Fala.real("oi", t0);
        assertFalse(fala.expirou(t0.plusSeconds(5), Duration.ofSeconds(10)));
        assertTrue(fala.expirou(t0.plusSeconds(11), Duration.ofSeconds(10)));
        assertTrue(new Fala("sem hora", TipoFala.AMBIENTE, null).expirou(t0, Duration.ofSeconds(10)));
    }

    @Test
    void trabalhador_mantem_limite_de_historico_e_imutabilidade() {
        Instant t0 = Instant.parse("2026-11-30T11:00:00Z");
        Trabalhador t = Trabalhador.principal(t0);
        for (int i = 0; i < Trabalhador.LIMITE_HISTORICO + 10; i++) {
            t = t.com(Atividade.LENDO, Fala.real("item " + i, t0.plusSeconds(i)), t0.plusSeconds(i));
        }
        assertEquals(Trabalhador.LIMITE_HISTORICO, t.historico().size());
        assertEquals("item 10", t.historico().get(0).texto());
        assertEquals("item " + (Trabalhador.LIMITE_HISTORICO + 9),
                t.historico().get(Trabalhador.LIMITE_HISTORICO - 1).texto());

        Trabalhador pensando = t.com(Atividade.PENSANDO, null, t0.plusSeconds(999));
        assertNotNull(pensando.fala());
        Trabalhador ocioso = pensando.comAtividade(Atividade.OCIOSO);
        assertEquals(Atividade.OCIOSO, ocioso.atividade());
        assertEquals(pensando.ultimoEvento(), ocioso.ultimoEvento());

        List<EventoResumo> mutavel = new ArrayList<>();
        Trabalhador copia = new Trabalhador("p", "p", Papel.PRINCIPAL, Atividade.ESPERANDO, null, t0, mutavel);
        mutavel.add(new EventoResumo(t0, Atividade.LENDO, "x"));
        assertTrue(copia.historico().isEmpty());
    }

    @Test
    void predio_e_sala_contam_e_isolam_listas() {
        Instant t0 = Instant.parse("2026-11-30T11:00:00Z");
        assertEquals(0, Predio.vazio().totalDeSalas());
        Trabalhador p = Trabalhador.principal(t0);
        Trabalhador s = Trabalhador.subagente("a1", "explore", t0);
        Sala sala = new Sala("s1", "Sala 1", t0, List.of(p, s));
        assertEquals(p, sala.principal());
        Predio predio = new Predio(t0, List.of(new Andar("p", "P", List.of(sala))));
        assertEquals(1, predio.totalDeSalas());
    }
}
