package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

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
}
