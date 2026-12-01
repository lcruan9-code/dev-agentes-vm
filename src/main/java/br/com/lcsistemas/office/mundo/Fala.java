package br.com.lcsistemas.office.mundo;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record Fala(String texto, TipoFala tipo, Instant em) {

    public static Fala real(String texto, Instant em) {
        return new Fala(texto, TipoFala.REAL, em);
    }

    public boolean expirou(Instant agora, Duration duracao) {
        Objects.requireNonNull(agora, "agora nao pode ser nulo");
        Objects.requireNonNull(duracao, "duracao nao pode ser nula");
        return em == null || em.plus(duracao).isBefore(agora);
    }
}
