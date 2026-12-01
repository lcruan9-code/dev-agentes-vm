package br.com.lcsistemas.office.mundo;

import java.time.Instant;
import java.util.List;

public record Predio(Instant atualizadoEm, List<Andar> andares) {

    public Predio {
        andares = andares == null ? List.of() : List.copyOf(andares);
    }

    public static Predio vazio() {
        return new Predio(Instant.EPOCH, List.of());
    }

    public int totalDeSalas() {
        return andares.stream().mapToInt(a -> a.salas().size()).sum();
    }
}
