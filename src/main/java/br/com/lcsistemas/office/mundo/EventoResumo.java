package br.com.lcsistemas.office.mundo;

import java.time.Instant;

/** Linha do histórico mostrada no painel lateral. */
public record EventoResumo(Instant momento, Atividade atividade, String texto) {
}
