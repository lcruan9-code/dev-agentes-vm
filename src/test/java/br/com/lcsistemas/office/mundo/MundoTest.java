package br.com.lcsistemas.office.mundo;

import static org.junit.jupiter.api.Assertions.*;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.ParserLinha;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class MundoTest {

    private final ParserLinha parser = new ParserLinha();
    private final Instant t0 = Instant.parse("2026-11-30T11:00:00Z");

    private EventoBruto principal(String json) {
        return parser.analisar(json, "C--PROJETOS", Origem.PRINCIPAL, null).orElseThrow();
    }

    private EventoBruto doSubagente(String json, String agente) {
        return parser.analisar(json, "C--PROJETOS", Origem.SUBAGENTE, agente).orElseThrow();
    }

    @Test
    void primeiro_evento_cria_andar_sala_e_principal() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));

        Predio predio = mundo.retrato();
        assertEquals(1, predio.andares().size());
        assertEquals("C--PROJETOS", predio.andares().get(0).id());
        assertEquals("C:\\PROJETOS", predio.andares().get(0).nome());
        assertEquals(1, predio.totalDeSalas());
        assertEquals(Papel.PRINCIPAL, predio.andares().get(0).salas().get(0)
                .trabalhadores().get(0).papel());
    }

    @Test
    void titulo_vira_placa_da_sala() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(
                principal("{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}"),
                principal("{\"type\":\"custom-title\",\"customTitle\":\"Projeto A\",\"sessionId\":\"s1\"}")));

        assertEquals("Projeto A", mundo.retrato().andares().get(0).salas().get(0).titulo());
    }

    @Test
    void linha_de_subagente_cria_o_segundo_trabalhador() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(
                principal("{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}"),
                doSubagente("{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:02Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Read\",\"input\":{}}]}}",
                        "agent-a7")));

        Sala sala = mundo.retrato().andares().get(0).salas().get(0);
        assertEquals(2, sala.trabalhadores().size());
        Trabalhador sub = sala.trabalhadores().stream()
                .filter(t -> t.papel() == Papel.SUBAGENTE).findFirst().orElseThrow();
        assertEquals("agent-a7", sub.id());
        assertEquals(Atividade.LENDO, sub.atividade());
    }

    @Test
    void agent_despachado_cria_trabalhador_despachado() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(principal(
                "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Agent\","
                        + "\"input\":{\"description\":\"Explorar\",\"subagent_type\":\"Explore\"}}]}}")));

        Sala sala = mundo.retrato().andares().get(0).salas().get(0);
        assertEquals(Atividade.DESPACHANDO, sala.principal().atividade());
        assertEquals(2, sala.trabalhadores().size());
        assertTrue(sala.trabalhadores().stream()
                .anyMatch(t -> t.id().equals("despachado-Explore") && t.nome().equals("Explore")));
    }

    @Test
    void sem_evento_o_trabalhador_fica_ocioso() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));
        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));

        mundo.avancarRelogio(t0.plus(Duration.ofMinutes(11)));

        assertEquals(Atividade.OCIOSO,
                mundo.retrato().andares().get(0).salas().get(0).principal().atividade());
    }

    @Test
    void retrato_e_estavel_entre_chamadas_sem_evento() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));
        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));

        Predio primeiro = mundo.retrato();
        Predio segundo = mundo.retrato();
        assertSame(primeiro, segundo);

        mundo.avancarRelogio(t0.plus(Duration.ofMinutes(1)));
        assertSame(primeiro, mundo.retrato());
    }

    @Test
    void preserva_ordem_do_arquivo_e_nao_retrocede_ultimo_evento_por_horario_antigo() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));

        mundo.aplicar(List.of(
                principal("{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:10:05Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Bash\",\"input\":{}}]}}"),
                principal("{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:07:45Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Read\",\"input\":{}}]}}")));

        // A ultima acao na ordem do arquivo e Read, mesmo com horario menor que Bash
        Sala sala = mundo.retrato().andares().get(0).salas().get(0);
        assertEquals(Atividade.LENDO, sala.principal().atividade());

        // Relogio aos 11:18:00 (menos de 10 min depois de 11:10:05, mais de 10 min depois de 11:07:45)
        mundo.avancarRelogio(Instant.parse("2026-11-30T11:18:00Z"));
        assertEquals(Atividade.LENDO,
                mundo.retrato().andares().get(0).salas().get(0).principal().atividade());
    }

    @Test
    void ignora_eventos_desconhecidos_sem_criar_sala_e_sem_sujar_retrato() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));
        Predio inicial = mundo.retrato();

        mundo.aplicar(List.of(
                principal("{\"type\":\"atis-latch\",\"sessionId\":\"s1\"}"),
                principal("{\"type\":\"user\"}"), // sem sessionId
                doSubagente("{\"type\":\"assistant\",\"sessionId\":\"s1\","
                        + "\"message\":{\"content\":[{\"type\":\"text\",\"text\":\"oi\"}]}}", null)));

        assertEquals(0, mundo.retrato().totalDeSalas());
        assertSame(inicial, mundo.retrato());
    }

    @Test
    void retrato_publicado_nao_muda_quando_novos_eventos_chegam() {
        Mundo mundo = new Mundo(Duration.ofMinutes(10));
        mundo.aplicar(List.of(principal(
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}")));
        Predio antes = mundo.retrato();

        mundo.aplicar(List.of(principal(
                "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:01:00Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Edit\",\"input\":{}}]}}")));
        Predio depois = mundo.retrato();

        assertEquals(Atividade.ESPERANDO, antes.andares().get(0).salas().get(0).principal().atividade());
        assertEquals(Atividade.ESCREVENDO, depois.andares().get(0).salas().get(0).principal().atividade());
    }
}
