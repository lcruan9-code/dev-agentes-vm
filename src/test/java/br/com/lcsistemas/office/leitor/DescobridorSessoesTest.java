package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DescobridorSessoesTest {

    @TempDir Path raiz;

    private final Instant agora = Instant.parse("2026-11-30T12:00:00Z");

    private Path criar(String caminho, Instant modificado) throws IOException {
        Path arquivo = raiz.resolve(caminho);
        Files.createDirectories(arquivo.getParent());
        Files.writeString(arquivo, "{}\n");
        Files.setLastModifiedTime(arquivo, FileTime.from(modificado));
        return arquivo;
    }

    @Test
    void acha_sessao_principal_e_subagente_do_mesmo_projeto() throws IOException {
        criar("C--PROJETOS/s1.jsonl", agora.minus(Duration.ofHours(1)));
        criar("C--PROJETOS/s1/subagents/agent-a99.jsonl", agora.minus(Duration.ofMinutes(5)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertEquals(2, fontes.size());
        FonteSessao principal = fontes.stream()
                .filter(f -> f.origem() == Origem.PRINCIPAL).findFirst().orElseThrow();
        assertEquals("C--PROJETOS", principal.projeto());
        assertEquals("s1", principal.sessaoId());
        assertNull(principal.agenteId());

        FonteSessao sub = fontes.stream()
                .filter(f -> f.origem() == Origem.SUBAGENTE).findFirst().orElseThrow();
        assertEquals("s1", sub.sessaoId());
        assertEquals("agent-a99", sub.agenteId());
    }

    @Test
    void ignora_arquivo_fora_da_janela() throws IOException {
        criar("C--PROJETOS/antigo.jsonl", agora.minus(Duration.ofDays(9)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertTrue(fontes.isEmpty());
    }

    @Test
    void pasta_de_projeto_vazia_nao_gera_fonte_nem_erro() throws IOException {
        Files.createDirectories(raiz.resolve("vazio"));
        long antes = DescobridorSessoes.falhasAcumuladas();

        assertTrue(DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora).isEmpty());
        assertEquals(antes, DescobridorSessoes.falhasAcumuladas());
    }

    @Test
    void pasta_subagents_vazia_nao_gera_fonte() throws IOException {
        Files.createDirectories(raiz.resolve("P/s1/subagents"));

        assertTrue(DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora).isEmpty());
    }

    @Test
    void arquivo_que_nao_e_jsonl_e_ignorado_no_projeto_e_em_subagents() throws IOException {
        criar("P/notas.txt", agora.minus(Duration.ofMinutes(1)));
        criar("P/s1/subagents/notas.txt", agora.minus(Duration.ofMinutes(1)));

        assertTrue(DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora).isEmpty());
    }

    @Test
    void pasta_de_sessao_sem_subagents_nao_quebra_a_varredura() throws IOException {
        Files.createDirectories(raiz.resolve("P/s1/outra"));
        criar("P/s1.jsonl", agora.minus(Duration.ofMinutes(1)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertEquals(1, fontes.size());
        assertEquals(Origem.PRINCIPAL, fontes.get(0).origem());
    }

    @Test
    void arquivo_exatamente_no_limite_da_janela_e_excluido() throws IOException {
        Duration janela = Duration.ofHours(24);
        criar("P/limite.jsonl", agora.minus(janela));
        criar("P/dentro.jsonl", agora.minus(janela).plusSeconds(1));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, janela, agora);

        assertEquals(1, fontes.size());
        assertEquals("dentro", fontes.get(0).sessaoId());
    }

    @Test
    void subagente_dentro_da_janela_entra_mesmo_com_principal_fora() throws IOException {
        criar("P/s1.jsonl", agora.minus(Duration.ofDays(9)));
        criar("P/s1/subagents/agent-x.jsonl", agora.minus(Duration.ofMinutes(2)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertEquals(1, fontes.size());
        assertEquals(Origem.SUBAGENTE, fontes.get(0).origem());
    }

    @Test
    void chave_distingue_principal_e_subagente_da_mesma_sessao() throws IOException {
        criar("P/s1.jsonl", agora.minus(Duration.ofMinutes(1)));
        criar("P/s1/subagents/agent-x.jsonl", agora.minus(Duration.ofMinutes(1)));

        List<FonteSessao> fontes = DescobridorSessoes.descobrir(raiz, Duration.ofHours(24), agora);

        assertEquals(2, fontes.size());
        assertNotEquals(fontes.get(0).chave(), fontes.get(1).chave());
    }

    @Test
    void falha_e_contada_a_cada_vez_mas_logada_uma_vez_por_caminho() {
        Path ruim = raiz.resolve("ruim");
        List<LogRecord> registros = new ArrayList<>();
        Logger log = Logger.getLogger(DescobridorSessoes.class.getName());
        Handler captura = new Handler() {
            @Override public void publish(LogRecord r) { registros.add(r); }
            @Override public void flush() { }
            @Override public void close() { }
        };
        log.addHandler(captura);
        try {
            long antes = DescobridorSessoes.falhasAcumuladas();

            DescobridorSessoes.registrarFalha(ruim, new IOException("x"));
            DescobridorSessoes.registrarFalha(ruim, new IOException("x"));

            assertEquals(antes + 2, DescobridorSessoes.falhasAcumuladas());
            assertEquals(1, registros.size());
            assertEquals(Level.WARNING, registros.get(0).getLevel());
            assertTrue(registros.get(0).getMessage().contains(ruim.toString()));
        } finally {
            log.removeHandler(captura);
        }
    }

    @Test
    void raiz_que_e_arquivo_devolve_lista_vazia() throws IOException {
        Path arquivo = criar("solto.txt", agora);

        assertTrue(DescobridorSessoes.descobrir(arquivo, Duration.ofHours(24), agora).isEmpty());
    }

    @Test
    void raiz_inexistente_devolve_lista_vazia() {
        List<FonteSessao> fontes = DescobridorSessoes.descobrir(
                raiz.resolve("nao-existe"), Duration.ofHours(24), agora);

        assertTrue(fontes.isEmpty());
    }
}
