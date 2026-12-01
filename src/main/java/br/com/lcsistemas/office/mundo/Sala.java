package br.com.lcsistemas.office.mundo;

import java.time.Instant;
import java.util.List;

public record Sala(
        String sessaoId,
        String titulo,
        Instant ultimoEvento,
        List<Trabalhador> trabalhadores) {

    public Sala {
        trabalhadores = trabalhadores == null ? List.of() : List.copyOf(trabalhadores);
    }

    public Trabalhador principal() {
        return trabalhadores.stream()
                .filter(t -> t.papel() == Papel.PRINCIPAL)
                .findFirst()
                .orElseThrow();
    }
}
