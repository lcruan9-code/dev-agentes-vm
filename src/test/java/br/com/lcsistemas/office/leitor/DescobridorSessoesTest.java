package br.com.lcsistemas.office.leitor;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
    void raiz_inexistente_devolve_lista_vazia() {
        List<FonteSessao> fontes = DescobridorSessoes.descobrir(
                raiz.resolve("nao-existe"), Duration.ofHours(24), agora);

        assertTrue(fontes.isEmpty());
    }
}
