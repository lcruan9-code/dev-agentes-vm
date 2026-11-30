package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ParserLinhaTest {

    private final ParserLinha parser = new ParserLinha();

    @Test
    void reconhece_linha_de_usuario() {
        // Arrange
        String linha = """
            {"type":"user","sessionId":"s1","timestamp":"2026-11-30T18:11:17.219Z",
             "message":{"role":"user","content":"ola"}}""".replace("\n", "");

        // Act
        Optional<EventoBruto> evento = parser.analisar(linha, "C--PROJETOS", Origem.PRINCIPAL, null);

        // Assert
        assertTrue(evento.isPresent());
        assertEquals(TipoEvento.USUARIO, evento.get().tipo());
        assertEquals("s1", evento.get().sessaoId());
        assertEquals(Instant.parse("2026-11-30T18:11:17.219Z"), evento.get().momento());
    }

    @Test
    void tipo_desconhecido_vira_evento_generico() {
        String linha = "{\"type\":\"atis-latch\",\"sessionId\":\"s1\"}";

        Optional<EventoBruto> evento = parser.analisar(linha, "p", Origem.PRINCIPAL, null);

        assertTrue(evento.isPresent());
        assertEquals(TipoEvento.DESCONHECIDO, evento.get().tipo());
    }

    @Test
    void linha_corrompida_e_descartada_sem_excecao() {
        Optional<EventoBruto> evento = parser.analisar("{isso nao e json", "p", Origem.PRINCIPAL, null);

        assertTrue(evento.isEmpty());
    }

    @Test
    void linha_sem_timestamp_vem_com_momento_nulo() {
        String linha = "{\"type\":\"custom-title\",\"customTitle\":\"Hermes3D\",\"sessionId\":\"s1\"}";

        EventoBruto evento = parser.analisar(linha, "p", Origem.PRINCIPAL, null).orElseThrow();

        assertEquals(TipoEvento.TITULO, evento.tipo());
        assertNull(evento.momento());
    }

    @Test
    void trabalhador_da_origem_principal_e_principal() {
        // Arrange
        EventoBruto evento = parser.analisar("{\"type\":\"user\"}", "p", Origem.PRINCIPAL, null).orElseThrow();

        // Act
        String trabalhador = evento.trabalhadorId();

        // Assert
        assertEquals("principal", trabalhador);
    }

    @Test
    void trabalhador_do_subagente_e_o_agente_informado() {
        EventoBruto evento = parser.analisar("{\"type\":\"user\"}", "p", Origem.SUBAGENTE, "agent-7").orElseThrow();

        assertEquals("agent-7", evento.trabalhadorId());
    }

    @ParameterizedTest
    @CsvSource({
        "user, USUARIO",
        "assistant, ASSISTENTE",
        "custom-title, TITULO",
        "ai-title, TITULO",
        "agent-name, TITULO",
        "system, SISTEMA",
        "cost-state, CUSTO",
        "tools-used, FERRAMENTAS_USADAS",
        "queue-operation, FILA",
        "qualquer-outro, DESCONHECIDO"
    })
    void mapeia_type_para_tipo_de_evento(String type, TipoEvento esperado) {
        String linha = "{\"type\":\"" + type + "\"}";

        EventoBruto evento = parser.analisar(linha, "p", Origem.PRINCIPAL, null).orElseThrow();

        assertEquals(esperado, evento.tipo());
    }

    @Test
    void linha_em_branco_e_nula_devolvem_vazio_sem_contar_descarte() {
        assertTrue(parser.analisar("   ", "p", Origem.PRINCIPAL, null).isEmpty());
        assertTrue(parser.analisar(null, "p", Origem.PRINCIPAL, null).isEmpty());
        assertEquals(0, parser.descartadas());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[1]", "42"})
    void json_que_nao_e_objeto_devolve_vazio(String linha) {
        assertTrue(parser.analisar(linha, "p", Origem.PRINCIPAL, null).isEmpty());
    }

    @Test
    void type_ausente_vira_desconhecido_e_session_id_ausente_vira_nulo() {
        EventoBruto evento = parser.analisar("{\"foo\":1}", "p", Origem.PRINCIPAL, null).orElseThrow();

        assertEquals(TipoEvento.DESCONHECIDO, evento.tipo());
        assertNull(evento.sessaoId());
    }

    @Test
    void timestamp_invalido_vira_momento_nulo() {
        EventoBruto evento = parser.analisar("{\"type\":\"user\",\"timestamp\":\"ontem\"}", "p", Origem.PRINCIPAL, null)
                .orElseThrow();

        assertNull(evento.momento());
    }

    @Test
    void repassa_projeto_origem_e_agente_para_o_evento() {
        EventoBruto evento = parser.analisar("{\"type\":\"user\"}", "C--PROJETOS", Origem.SUBAGENTE, "a1").orElseThrow();

        assertEquals("C--PROJETOS", evento.projeto());
        assertEquals(Origem.SUBAGENTE, evento.origem());
        assertEquals("a1", evento.agenteId());
        assertTrue(evento.payload().isObject());
    }

    @Test
    void conta_linhas_descartadas() {
        parser.analisar("{isso nao e json", "p", Origem.PRINCIPAL, null);
        parser.analisar("[1]", "p", Origem.PRINCIPAL, null);

        assertEquals(2, parser.descartadas());
    }
}
