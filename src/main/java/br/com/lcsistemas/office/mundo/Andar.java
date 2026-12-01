package br.com.lcsistemas.office.mundo;

import java.util.List;

public record Andar(String id, String nome, List<Sala> salas) {

    public Andar {
        salas = salas == null ? List.of() : List.copyOf(salas);
    }
}
