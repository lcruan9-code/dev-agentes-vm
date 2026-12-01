package br.com.lcsistemas.office.leitor;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Orquestra a leitura: descobre os arquivos da janela, mantém um tail por arquivo
 * e devolve os eventos novos intercalados por momento.
 *
 * <p>A ordem das linhas dentro de cada arquivo é sempre preservada. Para intercalar arquivos
 * entre si, cada evento recebe uma chave efetiva (o maior horário não nulo já visto naquele
 * arquivo, ou {@link Instant#MIN} antes do primeiro) e a lista sai ordenada de forma estável
 * por essa chave. O {@code momento} do evento entregue não é alterado.
 *
 * <p>Os tails nunca saem do mapa: um arquivo que some da varredura por um ciclo (falha
 * momentânea, janela) retoma de onde parou quando reaparece, sem reentregar linhas.
 *
 * <p><b>Cadência separada:</b> quando {@code intervaloDescoberta} é maior que zero, a varredura
 * de diretórios só roda nessa cadência enquanto a leitura incremental dos arquivos já conhecidos
 * roda em toda chamada a {@link #coletar(Instant)}.
 *
 * <p><b>Uso por uma thread só:</b> a classe guarda estado mutável sem sincronização.
 *
 * <p><b>Primeira coleta:</b> devolve o rabo (as últimas {@code ultimasLinhas} linhas) de cada
 * arquivo de uma vez, o que pode trazer milhares de eventos históricos. Quem consome deve usar
 * o {@code momento} de cada evento para não tratar evento antigo como ação do momento.
 */
public final class LeitorEscritorio {

    private record Chaveado(Instant chave, EventoBruto evento) {}

    private final Path raiz;
    private final Duration janela;
    private final int ultimasLinhas;
    private final Duration intervaloDescoberta;
    private final ParserLinha parser = new ParserLinha();
    private final Map<String, TailArquivo> tails = new HashMap<>();
    private List<FonteSessao> fontesConhecidas = List.of();
    private Instant ultimaDescoberta;

    public LeitorEscritorio(Path raiz, Duration janela, int ultimasLinhas) {
        this(raiz, janela, ultimasLinhas, Duration.ZERO);
    }

    public LeitorEscritorio(
            Path raiz, Duration janela, int ultimasLinhas, Duration intervaloDescoberta) {
        if (ultimasLinhas < 0) {
            throw new IllegalArgumentException(
                    "ultimasLinhas nao pode ser negativo: " + ultimasLinhas);
        }
        Objects.requireNonNull(intervaloDescoberta, "intervaloDescoberta nao pode ser nulo");
        if (intervaloDescoberta.isNegative()) {
            throw new IllegalArgumentException(
                    "intervaloDescoberta nao pode ser negativo: " + intervaloDescoberta);
        }
        this.raiz = raiz;
        this.janela = janela;
        this.ultimasLinhas = ultimasLinhas;
        this.intervaloDescoberta = intervaloDescoberta;
    }

    public List<EventoBruto> coletar(Instant agora) {
        Objects.requireNonNull(agora, "agora nao pode ser nulo");
        if (deveDescobrir(agora)) {
            fontesConhecidas = DescobridorSessoes.descobrir(raiz, janela, agora);
            ultimaDescoberta = agora;
        }
        List<Chaveado> novos = new ArrayList<>();
        for (FonteSessao fonte : fontesConhecidas) {
            TailArquivo tail = tails.computeIfAbsent(fonte.chave(), chave -> abrir(fonte));
            if (tail == null) {
                continue;
            }
            lerFonte(fonte, tail, novos);
        }
        novos.sort(Comparator.comparing(Chaveado::chave));
        List<EventoBruto> saida = new ArrayList<>(novos.size());
        for (Chaveado c : novos) {
            saida.add(c.evento());
        }
        return List.copyOf(saida);
    }

    private boolean deveDescobrir(Instant agora) {
        if (ultimaDescoberta == null || intervaloDescoberta.isZero()) {
            return true;
        }
        if (agora.isBefore(ultimaDescoberta)) {
            return true;
        }
        return !agora.isBefore(ultimaDescoberta.plus(intervaloDescoberta));
    }

    private void lerFonte(FonteSessao fonte, TailArquivo tail, List<Chaveado> destino) {
        Instant chave = Instant.MIN;
        try {
            for (String linha : tail.lerNovasLinhas()) {
                var analisado = parser.analisar(
                        linha, fonte.projeto(), fonte.origem(), fonte.agenteId());
                if (analisado.isEmpty()) {
                    continue;
                }
                EventoBruto evento = comSessao(analisado.get(), fonte);
                Instant momento = evento.momento();
                if (momento != null && momento.isAfter(chave)) {
                    chave = momento;
                }
                destino.add(new Chaveado(chave, evento));
            }
        } catch (IOException e) {
            // arquivo pode estar sendo gravado agora: tenta de novo no próximo ciclo
            DescobridorSessoes.registrarFalha(fonte.arquivo(), e);
        }
    }

    private TailArquivo abrir(FonteSessao fonte) {
        try {
            return TailArquivo.doFim(fonte.arquivo(), ultimasLinhas);
        } catch (IOException e) {
            DescobridorSessoes.registrarFalha(fonte.arquivo(), e);
            return null;
        }
    }

    /** A linha do subagente não traz o sessionId do pai; o caminho traz. */
    private static EventoBruto comSessao(EventoBruto evento, FonteSessao fonte) {
        if (evento.sessaoId() != null && fonte.origem() == Origem.PRINCIPAL) {
            return evento;
        }
        return new EventoBruto(evento.tipo(), evento.momento(), fonte.sessaoId(),
                evento.projeto(), evento.origem(), evento.agenteId(), evento.payload());
    }
}
