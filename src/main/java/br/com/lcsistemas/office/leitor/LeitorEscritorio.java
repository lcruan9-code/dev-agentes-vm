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

/**
 * Orquestra a leitura: descobre os arquivos da janela, mantém um tail por arquivo
 * e devolve os eventos novos em ordem de momento.
 *
 * <p>Os tails nunca saem do mapa: um arquivo que some da varredura por um ciclo (falha
 * momentânea, janela) retoma de onde parou quando reaparece, sem reentregar linhas.
 */
public final class LeitorEscritorio {

    private final Path raiz;
    private final Duration janela;
    private final int ultimasLinhas;
    private final ParserLinha parser = new ParserLinha();
    private final Map<String, TailArquivo> tails = new HashMap<>();

    public LeitorEscritorio(Path raiz, Duration janela, int ultimasLinhas) {
        this.raiz = raiz;
        this.janela = janela;
        this.ultimasLinhas = ultimasLinhas;
    }

    public List<EventoBruto> coletar(Instant agora) {
        List<EventoBruto> novos = new ArrayList<>();
        for (FonteSessao fonte : DescobridorSessoes.descobrir(raiz, janela, agora)) {
            TailArquivo tail = tails.computeIfAbsent(fonte.chave(), chave -> abrir(fonte));
            if (tail == null) {
                continue;
            }
            try {
                for (String linha : tail.lerNovasLinhas()) {
                    parser.analisar(linha, fonte.projeto(), fonte.origem(), fonte.agenteId())
                            .map(evento -> comSessao(evento, fonte))
                            .ifPresent(novos::add);
                }
            } catch (IOException e) {
                // arquivo pode estar sendo gravado agora: tenta de novo no próximo ciclo
            }
        }
        novos.sort(Comparator.comparing(EventoBruto::momento,
                Comparator.nullsFirst(Comparator.naturalOrder())));
        return List.copyOf(novos);
    }

    private TailArquivo abrir(FonteSessao fonte) {
        try {
            return TailArquivo.doFim(fonte.arquivo(), ultimasLinhas);
        } catch (IOException e) {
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
