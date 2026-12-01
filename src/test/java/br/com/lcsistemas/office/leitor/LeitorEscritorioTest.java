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
}
