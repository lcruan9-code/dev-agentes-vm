package br.com.lcsistemas.office.mundo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record Trabalhador(
        String id,
        String nome,
        Papel papel,
        Atividade atividade,
        Fala fala,
        Instant ultimoEvento,
        List<EventoResumo> historico) {

    public static final int LIMITE_HISTORICO = 200;

    public Trabalhador {
        historico = historico == null ? List.of() : List.copyOf(historico);
    }

    public static Trabalhador principal(Instant em) {
        return new Trabalhador("principal", "principal", Papel.PRINCIPAL,
                Atividade.ESPERANDO, null, em, List.of());
    }

    public static Trabalhador subagente(String id, String nome, Instant em) {
        return new Trabalhador(id, nome, Papel.SUBAGENTE,
                Atividade.ESPERANDO, null, em, List.of());
    }

    public Trabalhador com(Atividade novaAtividade, Fala novaFala, Instant em) {
        List<EventoResumo> novo = new ArrayList<>(historico);
        novo.add(new EventoResumo(em, novaAtividade, novaFala == null ? null : novaFala.texto()));
        while (novo.size() > LIMITE_HISTORICO) {
            novo.remove(0);
        }
        Instant maisRecente = ultimoEvento != null && (em == null || ultimoEvento.isAfter(em))
                ? ultimoEvento
                : em;
        return new Trabalhador(id, nome, papel, novaAtividade,
                novaFala == null ? fala : novaFala, maisRecente, List.copyOf(novo));
    }

    public Trabalhador comAtividade(Atividade novaAtividade) {
        return new Trabalhador(id, nome, papel, novaAtividade, fala, ultimoEvento, historico);
    }
}
