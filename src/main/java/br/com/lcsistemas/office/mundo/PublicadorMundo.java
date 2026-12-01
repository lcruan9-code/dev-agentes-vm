package br.com.lcsistemas.office.mundo;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/** Ponte entre a thread que lê e a thread que desenha. Troca por referência, sem trava. */
public final class PublicadorMundo {

    private final AtomicReference<Predio> atual = new AtomicReference<>(Predio.vazio());

    public Predio ultimo() {
        return atual.get();
    }

    public void publicar(Predio predio) {
        atual.set(Objects.requireNonNull(predio, "predio nao pode ser nulo"));
    }
}
