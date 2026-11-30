package br.com.lcsistemas.office.leitor;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.READ;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Lê um arquivo que cresce, entregando só linhas completas.
 * Guarda o offset já consumido; nunca devolve linha sem quebra final.
 */
public final class TailArquivo {

    private static final int BLOCO_MAXIMO = 4 * 1024 * 1024;
    private static final byte QUEBRA = (byte) '\n';

    private final Path arquivo;
    private long offset;

    public TailArquivo(Path arquivo, long offsetInicial) {
        this.arquivo = arquivo;
        this.offset = Math.max(0, offsetInicial);
    }

    /** Começa a ler como se as últimas N linhas acabassem de chegar. */
    public static TailArquivo doFim(Path arquivo, int ultimasLinhas) throws IOException {
        long tamanho = Files.size(arquivo);
        long posicao = tamanho;
        int encontradas = 0;
        int bloco = 8192;
        try (SeekableByteChannel canal = Files.newByteChannel(arquivo, READ)) {
            while (posicao > 0 && encontradas <= ultimasLinhas) {
                long inicio = Math.max(0, posicao - bloco);
                int tamanhoLeitura = (int) (posicao - inicio);
                ByteBuffer buffer = ByteBuffer.allocate(tamanhoLeitura);
                canal.position(inicio);
                canal.read(buffer);
                byte[] dados = buffer.array();
                for (int i = tamanhoLeitura - 1; i >= 0; i--) {
                    if (dados[i] == QUEBRA) {
                        encontradas++;
                        if (encontradas > ultimasLinhas) {
                            return new TailArquivo(arquivo, inicio + i + 1);
                        }
                    }
                }
                posicao = inicio;
            }
        }
        return new TailArquivo(arquivo, 0);
    }

    public long offset() {
        return offset;
    }

    /** Devolve as linhas completas que apareceram desde a última chamada. */
    public List<String> lerNovasLinhas() throws IOException {
        if (!Files.exists(arquivo)) {
            return List.of();
        }
        try (SeekableByteChannel canal = Files.newByteChannel(arquivo, READ)) {
            long tamanho = canal.size();
            if (tamanho < offset) {
                offset = 0;
            }
            if (tamanho == offset) {
                return List.of();
            }
            int aLer = (int) Math.min(tamanho - offset, BLOCO_MAXIMO);
            ByteBuffer buffer = ByteBuffer.allocate(aLer);
            canal.position(offset);
            int lidos = canal.read(buffer);
            if (lidos <= 0) {
                return List.of();
            }
            byte[] dados = Arrays.copyOf(buffer.array(), lidos);
            int ultimaQuebra = ultimaQuebraEm(dados);
            if (ultimaQuebra < 0) {
                return List.of();
            }
            String texto = new String(dados, 0, ultimaQuebra + 1, UTF_8);
            offset += ultimaQuebra + 1;
            return texto.lines().filter(linha -> !linha.isBlank()).toList();
        }
    }

    private static int ultimaQuebraEm(byte[] dados) {
        for (int i = dados.length - 1; i >= 0; i--) {
            if (dados[i] == QUEBRA) {
                return i;
            }
        }
        return -1;
    }
}
