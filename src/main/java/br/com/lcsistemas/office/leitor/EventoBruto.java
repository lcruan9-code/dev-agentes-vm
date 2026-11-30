package br.com.lcsistemas.office.leitor;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

/**
 * Uma linha do .jsonl já desserializada, sem interpretação de negócio.
 *
 * <p>O {@code payload} é tratado como somente leitura e não deve ser modificado por quem consome.
 */
public record EventoBruto(
        TipoEvento tipo,
        Instant momento,
        String sessaoId,
        String projeto,
        Origem origem,
        String agenteId,
        JsonNode payload) {

    /** Identidade do trabalhador que produziu a linha. */
    public String trabalhadorId() {
        return origem == Origem.PRINCIPAL ? "principal" : agenteId;
    }
}
