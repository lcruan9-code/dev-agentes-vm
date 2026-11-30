package br.com.lcsistemas.office.leitor;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TailArquivoTest {

    @TempDir Path pasta;

    private Path arquivoCom(String conteudo) throws IOException {
        Path arquivo = pasta.resolve("sessao.jsonl");
        Files.writeString(arquivo, conteudo, UTF_8);
        return arquivo;
    }

    private void acrescentar(Path arquivo, String texto) throws IOException {
        Files.writeString(arquivo, texto, UTF_8, StandardOpenOption.APPEND);
    }

    @Test
    void le_apenas_o_que_chegou_depois() throws IOException {
        Path arquivo = arquivoCom("a\nb\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);

        assertEquals(List.of("a", "b"), tail.lerNovasLinhas());

        acrescentar(arquivo, "c\n");
        assertEquals(List.of("c"), tail.lerNovasLinhas());
    }

    @Test
    void nao_entrega_linha_sem_quebra_final() throws IOException {
        Path arquivo = arquivoCom("a\nparcial");
        TailArquivo tail = new TailArquivo(arquivo, 0);

        assertEquals(List.of("a"), tail.lerNovasLinhas());

        acrescentar(arquivo, "-completa\n");
        assertEquals(List.of("parcial-completa"), tail.lerNovasLinhas());
    }

    @Test
    void preserva_acento_e_emoji() throws IOException {
        Path arquivo = arquivoCom("migração ✅\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);

        assertEquals(List.of("migração ✅"), tail.lerNovasLinhas());
    }

    @Test
    void arquivo_truncado_volta_do_inicio() throws IOException {
        Path arquivo = arquivoCom("linha1\nlinha2\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);
        tail.lerNovasLinhas();

        Files.writeString(arquivo, "novo\n", UTF_8);

        assertEquals(List.of("novo"), tail.lerNovasLinhas());
    }

    @Test
    void do_fim_pega_so_as_ultimas_linhas() throws IOException {
        Path arquivo = arquivoCom("1\n2\n3\n4\n5\n");
        TailArquivo tail = TailArquivo.doFim(arquivo, 2);

        acrescentar(arquivo, "6\n");

        assertEquals(List.of("4", "5", "6"), tail.lerNovasLinhas());
    }
}
