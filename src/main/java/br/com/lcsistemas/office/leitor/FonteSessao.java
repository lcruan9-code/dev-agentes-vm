package br.com.lcsistemas.office.leitor;

import java.nio.file.Path;
import java.time.Instant;

/** Um arquivo .jsonl que vale a pena acompanhar. */
public record FonteSessao(
        Path arquivo,
        String projeto,
        String sessaoId,
        Origem origem,
        String agenteId,
        Instant modificadoEm) {

    public String chave() {
        return projeto + "/" + sessaoId + "/" + (agenteId == null ? "principal" : agenteId);
    }
}
