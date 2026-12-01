package br.com.lcsistemas.office.mundo;

import static org.junit.jupiter.api.Assertions.*;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import br.com.lcsistemas.office.leitor.TipoEvento;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CicloLeituraTest {

    @TempDir Path raiz;

    @Test
    void um_tick_le_o_arquivo_e_publica_o_predio() throws IOException {
        Path arquivo = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo,
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n");

        PublicadorMundo publicador = new PublicadorMundo();
        CicloLeitura ciclo = new CicloLeitura(
                new LeitorEscritorio(raiz, Duration.ofDays(3650), 80, Duration.ofSeconds(3)),
                new Mundo(Duration.ofMinutes(10)),
                publicador);

        assertEquals(0, publicador.ultimo().totalDeSalas());

        ciclo.tick(Instant.parse("2026-11-30T11:00:01Z"));

        assertEquals(1, publicador.ultimo().totalDeSalas());
    }

    @Test
    void publicador_comeca_vazio_e_rejeita_nulo() {
        PublicadorMundo publicador = new PublicadorMundo();
        assertEquals(0, publicador.ultimo().totalDeSalas());
        assertThrows(NullPointerException.class, () -> publicador.publicar(null));
    }

    @Test
    void leitura_incremental_roda_antes_da_proxima_descoberta() throws IOException {
        Path s1 = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(s1.getParent());
        Files.writeString(s1,
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n");

        Instant t0 = Instant.parse("2026-11-30T11:00:00Z");
        LeitorEscritorio leitor = new LeitorEscritorio(
                raiz, Duration.ofDays(3650), 80, Duration.ofSeconds(3));

        assertEquals(1, leitor.coletar(t0).size());

        // Surge nova sessao s2 aos 500ms, e s1 recebe nova linha aos 1000ms
        Path s2 = raiz.resolve("C--PROJETOS/s2.jsonl");
        Files.writeString(s2,
                "{\"type\":\"user\",\"sessionId\":\"s2\",\"timestamp\":\"2026-11-30T11:00:00.500Z\"}\n");
        assertTrue(leitor.coletar(t0.plusMillis(500)).isEmpty(),
                "descoberta nao deve rodar antes do intervalo configurado");

        Files.writeString(s1,
                "{\"type\":\"assistant\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:01Z\","
                        + "\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Read\",\"input\":{}}]}}\n",
                StandardOpenOption.APPEND);
        List<EventoBruto> aos1s = leitor.coletar(t0.plusSeconds(1));
        assertEquals(1, aos1s.size());
        assertEquals("s1", aos1s.get(0).sessaoId());
        assertEquals(TipoEvento.ASSISTENTE, aos1s.get(0).tipo());

        // Aos 3s a descoberta roda novamente e encontra s2
        List<EventoBruto> aos3s = leitor.coletar(t0.plusSeconds(3));
        assertEquals(1, aos3s.size());
        assertEquals("s2", aos3s.get(0).sessaoId());
    }

    @Test
    void iniciar_e_parar_publicam_em_thread_propria() throws Exception {
        Path arquivo = raiz.resolve("C--PROJETOS/s1.jsonl");
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo,
                "{\"type\":\"user\",\"sessionId\":\"s1\",\"timestamp\":\"2026-11-30T11:00:00Z\"}\n");

        PublicadorMundo publicador = new PublicadorMundo();
        CicloLeitura ciclo = new CicloLeitura(
                new LeitorEscritorio(raiz, Duration.ofDays(3650), 80, Duration.ofSeconds(3)),
                new Mundo(Duration.ofMinutes(10)),
                publicador);

        ciclo.iniciar(Duration.ofMillis(50));
        try {
            long limite = System.currentTimeMillis() + 2000;
            while (publicador.ultimo().totalDeSalas() == 0 && System.currentTimeMillis() < limite) {
                Thread.sleep(20);
            }
            assertEquals(1, publicador.ultimo().totalDeSalas());
        } finally {
            ciclo.parar();
        }
    }
}
