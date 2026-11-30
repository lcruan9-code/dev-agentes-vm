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
    void linha_maior_que_o_bloco_sai_inteira() throws IOException {
        String linha = "x".repeat(40);
        Path arquivo = arquivoCom(linha + "\n");
        TailArquivo tail = new TailArquivo(arquivo, 0, 16);

        assertEquals(List.of(linha), tail.lerNovasLinhas());
        assertEquals(41, tail.offset());
    }

    @Test
    void duas_linhas_com_a_primeira_maior_que_o_bloco() throws IOException {
        String grande = "g".repeat(50);
        Path arquivo = arquivoCom(grande + "\nok\n");
        TailArquivo tail = new TailArquivo(arquivo, 0, 16);

        assertEquals(List.of(grande, "ok"), tail.lerNovasLinhas());
    }

    @Test
    void linha_gigante_sem_quebra_final_espera_a_quebra() throws IOException {
        String linha = "z".repeat(40);
        Path arquivo = arquivoCom(linha);
        TailArquivo tail = new TailArquivo(arquivo, 0, 16);

        assertEquals(List.of(), tail.lerNovasLinhas());
        assertEquals(0, tail.offset());

        acrescentar(arquivo, "\n");
        assertEquals(List.of(linha), tail.lerNovasLinhas());
    }

    @Test
    void linha_acima_do_teto_e_pulada_sem_travar() throws IOException {
        Path arquivo = arquivoCom("y".repeat(50) + "\nok\n");
        TailArquivo tail = new TailArquivo(arquivo, 0, 16, 40);

        assertEquals(List.of("ok"), tail.lerNovasLinhas());
        assertEquals(1, tail.linhasIgnoradas());
        assertEquals(54, tail.offset());
    }

    @Test
    void linha_acima_do_teto_sem_quebra_final_nao_entrega_e_retoma_na_quebra() throws IOException {
        Path arquivo = arquivoCom("w".repeat(50));
        TailArquivo tail = new TailArquivo(arquivo, 0, 16, 40);

        assertEquals(List.of(), tail.lerNovasLinhas());
        assertEquals(0, tail.offset());

        acrescentar(arquivo, "\nseguinte\n");
        assertEquals(List.of("seguinte"), tail.lerNovasLinhas());
        assertEquals(1, tail.linhasIgnoradas());
        assertEquals(60, tail.offset());
    }

    @Test
    void descarte_e_contado_uma_vez_so_mesmo_com_varias_chamadas() throws IOException {
        Path arquivo = arquivoCom("v".repeat(50));
        TailArquivo tail = new TailArquivo(arquivo, 0, 16, 40);

        assertEquals(List.of(), tail.lerNovasLinhas());
        assertEquals(List.of(), tail.lerNovasLinhas());
        assertEquals(1, tail.linhasIgnoradas());

        acrescentar(arquivo, "v".repeat(30));
        assertEquals(List.of(), tail.lerNovasLinhas());
        assertEquals(1, tail.linhasIgnoradas());
    }

    @Test
    void offset_inicial_no_meio_de_linha_reinicia_do_comeco() throws IOException {
        Path arquivo = arquivoCom("aaa\nbbb\nccc\n");
        TailArquivo tail = new TailArquivo(arquivo, 5);

        assertEquals(List.of("aaa", "bbb", "ccc"), tail.lerNovasLinhas());
    }

    @Test
    void arquivo_substituido_por_outro_do_mesmo_tamanho_le_do_inicio() throws IOException {
        Path arquivo = arquivoCom("a\nb\n");
        TailArquivo tail = new TailArquivo(arquivo, 0);
        tail.lerNovasLinhas();

        Files.writeString(arquivo, "xxxx\nyyyy\n", UTF_8);

        assertEquals(List.of("xxxx", "yyyy"), tail.lerNovasLinhas());
    }

    @Test
    void do_fim_com_negativo_lanca_excecao() throws IOException {
        Path arquivo = arquivoCom("a\n");
        assertThrows(IllegalArgumentException.class, () -> TailArquivo.doFim(arquivo, -1));
    }

    @Test
    void bloco_nao_positivo_lanca_excecao() throws IOException {
        Path arquivo = arquivoCom("a\n");
        assertThrows(IllegalArgumentException.class, () -> new TailArquivo(arquivo, 0, 0));
    }

    @Test
    void arquivo_inexistente_nao_lanca() throws IOException {
        Path ausente = pasta.resolve("nao-existe.jsonl");

        assertEquals(List.of(), new TailArquivo(ausente, 0).lerNovasLinhas());
        assertEquals(0, TailArquivo.doFim(ausente, 3).offset());
    }

    @Test
    void do_fim_pega_so_as_ultimas_linhas() throws IOException {
        Path arquivo = arquivoCom("1\n2\n3\n4\n5\n");
        TailArquivo tail = TailArquivo.doFim(arquivo, 2);

        acrescentar(arquivo, "6\n");

        assertEquals(List.of("4", "5", "6"), tail.lerNovasLinhas());
    }
}
