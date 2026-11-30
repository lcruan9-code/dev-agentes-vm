package br.com.lcsistemas.office.leitor;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.READ;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê um arquivo que cresce, entregando só linhas completas.
 * Guarda o offset já consumido; nunca devolve linha sem quebra final.
 *
 * <p>Uso por uma thread só: {@code offset} não é seguro entre threads.
 *
 * <p>{@link #doFim(Path, int)} sobre arquivo cujo fim não tem {@code \n} pode
 * devolver uma linha a mais que a pedida (a linha parcial final conta como linha).
 *
 * <p>Linha maior que o bloco de leitura é lida por varredura adiante; se passar de
 * {@code LINHA_MAXIMA} é pulada e contada em {@link #linhasIgnoradas()}.
 */
public final class TailArquivo {

    static final int BLOCO_MAXIMO = 4 * 1024 * 1024;
    static final long LINHA_MAXIMA = 64L * 1024 * 1024;
    private static final int BLOCO_DO_FIM = 8192;
    private static final byte QUEBRA = (byte) '\n';

    private final Path arquivo;
    private final int blocoMaximo;
    private final long linhaMaxima;
    private long offset;
    private long linhasIgnoradas;

    public TailArquivo(Path arquivo, long offsetInicial) {
        this(arquivo, offsetInicial, BLOCO_MAXIMO, LINHA_MAXIMA);
    }

    TailArquivo(Path arquivo, long offsetInicial, int blocoMaximo) {
        this(arquivo, offsetInicial, blocoMaximo, LINHA_MAXIMA);
    }

    TailArquivo(Path arquivo, long offsetInicial, int blocoMaximo, long linhaMaxima) {
        if (blocoMaximo <= 0) {
            throw new IllegalArgumentException("blocoMaximo deve ser positivo: " + blocoMaximo);
        }
        this.arquivo = arquivo;
        this.offset = Math.max(0, offsetInicial);
        this.blocoMaximo = blocoMaximo;
        this.linhaMaxima = linhaMaxima;
    }

    /** Começa a ler como se as últimas N linhas acabassem de chegar. */
    public static TailArquivo doFim(Path arquivo, int ultimasLinhas) throws IOException {
        if (ultimasLinhas < 0) {
            throw new IllegalArgumentException("ultimasLinhas não pode ser negativo: " + ultimasLinhas);
        }
        try (SeekableByteChannel canal = Files.newByteChannel(arquivo, READ)) {
            long posicao = canal.size();
            int encontradas = 0;
            while (posicao > 0 && encontradas <= ultimasLinhas) {
                long inicio = Math.max(0, posicao - BLOCO_DO_FIM);
                int tamanhoLeitura = (int) (posicao - inicio);
                ByteBuffer buffer = ByteBuffer.allocate(tamanhoLeitura);
                canal.position(inicio);
                while (buffer.hasRemaining() && canal.read(buffer) >= 0) {
                    // preenche o buffer: read pode devolver menos que o pedido
                }
                byte[] dados = buffer.array();
                for (int i = buffer.position() - 1; i >= 0; i--) {
                    if (dados[i] == QUEBRA) {
                        encontradas++;
                        if (encontradas > ultimasLinhas) {
                            return new TailArquivo(arquivo, inicio + i + 1);
                        }
                    }
                }
                posicao = inicio;
            }
        } catch (NoSuchFileException e) {
            return new TailArquivo(arquivo, 0);
        }
        return new TailArquivo(arquivo, 0);
    }

    public long offset() {
        return offset;
    }

    /** Quantas linhas maiores que o teto foram puladas. */
    public long linhasIgnoradas() {
        return linhasIgnoradas;
    }

    /** Devolve as linhas completas que apareceram desde a última chamada. */
    public List<String> lerNovasLinhas() throws IOException {
        try (SeekableByteChannel canal = Files.newByteChannel(arquivo, READ)) {
            List<String> resultado = new ArrayList<>();
            while (true) {
                long tamanho = canal.size();
                if (tamanho < offset || (offset > 0 && !byteAnteriorEhQuebra(canal))) {
                    offset = 0;
                }
                if (tamanho == offset) {
                    return resultado;
                }
                int aLer = (int) Math.min(tamanho - offset, blocoMaximo);
                byte[] dados = lerBytes(canal, offset, aLer);
                int ultimaQuebra = ultimaQuebraEm(dados);
                if (ultimaQuebra >= 0) {
                    resultado.addAll(decodificar(dados, ultimaQuebra + 1));
                    offset += ultimaQuebra + 1;
                    return resultado;
                }
                if (dados.length == 0 || offset + dados.length >= tamanho) {
                    return resultado; // linha ainda sendo escrita
                }
                long quebra = procurarQuebra(canal, offset + dados.length);
                if (quebra < 0) {
                    return resultado; // linha gigante ainda incompleta
                }
                long tamanhoLinha = quebra - offset + 1;
                if (tamanhoLinha > linhaMaxima) {
                    offset = quebra + 1;
                    linhasIgnoradas++;
                } else {
                    byte[] linha = lerBytes(canal, offset, (int) tamanhoLinha);
                    resultado.addAll(decodificar(linha, linha.length));
                    offset = quebra + 1;
                }
            }
        } catch (NoSuchFileException e) {
            return List.of();
        }
    }

    private boolean byteAnteriorEhQuebra(SeekableByteChannel canal) throws IOException {
        byte[] anterior = lerBytes(canal, offset - 1, 1);
        return anterior.length == 1 && anterior[0] == QUEBRA;
    }

    /** Lê até {@code quantidade} bytes a partir de {@code posicao}; devolve só os lidos. */
    private static byte[] lerBytes(SeekableByteChannel canal, long posicao, int quantidade)
            throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(quantidade);
        canal.position(posicao);
        while (buffer.hasRemaining() && canal.read(buffer) >= 0) {
            // preenche o buffer
        }
        byte[] dados = new byte[buffer.position()];
        buffer.flip();
        buffer.get(dados);
        return dados;
    }

    /** Posição absoluta do primeiro {@code \n} a partir de {@code inicio}, ou -1. */
    private long procurarQuebra(SeekableByteChannel canal, long inicio) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(blocoMaximo);
        long posicao = inicio;
        while (posicao < canal.size()) {
            buffer.clear();
            canal.position(posicao);
            int lidos = canal.read(buffer);
            if (lidos <= 0) {
                break;
            }
            for (int i = 0; i < lidos; i++) {
                if (buffer.get(i) == QUEBRA) {
                    return posicao + i;
                }
            }
            posicao += lidos;
        }
        return -1;
    }

    private static List<String> decodificar(byte[] dados, int tamanho) {
        return new String(dados, 0, tamanho, UTF_8).lines().filter(linha -> !linha.isBlank()).toList();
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
