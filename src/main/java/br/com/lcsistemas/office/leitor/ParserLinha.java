package br.com.lcsistemas.office.leitor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** Converte uma linha de texto em EventoBruto. Linha ruim é descartada, nunca explode. */
public final class ParserLinha {

    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicLong descartadas = new AtomicLong();

    /** Quantidade de linhas não vazias descartadas (JSON inválido ou que não é objeto). */
    public long descartadas() {
        return descartadas.get();
    }

    public Optional<EventoBruto> analisar(String linha, String projeto, Origem origem, String agenteId) {
        if (linha == null || linha.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode no = mapper.readTree(linha);
            if (no == null || !no.isObject()) {
                descartadas.incrementAndGet();
                return Optional.empty();
            }
            return Optional.of(new EventoBruto(
                    TipoEvento.de(texto(no, "type")),
                    momento(texto(no, "timestamp")),
                    texto(no, "sessionId"),
                    projeto,
                    origem,
                    agenteId,
                    no));
        } catch (JsonProcessingException e) {
            descartadas.incrementAndGet();
            return Optional.empty();
        }
    }

    private static String texto(JsonNode no, String campo) {
        JsonNode valor = no.get(campo);
        return valor == null || valor.isNull() ? null : valor.asText();
    }

    private static Instant momento(String bruto) {
        if (bruto == null) {
            return null;
        }
        try {
            return Instant.parse(bruto);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
