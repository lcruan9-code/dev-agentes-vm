package br.com.lcsistemas.office.mundo;

import br.com.lcsistemas.office.leitor.EventoBruto;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;

/** Traduz uma linha do transcript no que o boneco passa a fazer. Tabela da spec, seção 4. */
public final class RegrasAtividade {

    public static final int LIMITE_FALA = 160;

    /** Resultado da leitura de um evento. Campos nulos significam "nada a dizer". */
    public record Leitura(
            Atividade atividade,
            String falaReal,
            String subagenteDespachado,
            String subagenteConcluido) {
    }

    private RegrasAtividade() {
    }

    public static Optional<Leitura> interpretar(EventoBruto evento) {
        if (evento == null || evento.payload() == null || evento.tipo() == null) {
            return Optional.empty();
        }
        return switch (evento.tipo()) {
            case USUARIO -> doUsuario(evento);
            case FILA -> Optional.of(new Leitura(
                    Atividade.ESPERANDO, cortar(textoDoUsuario(evento)), null, null));
            case ASSISTENTE -> doAssistente(evento);
            default -> Optional.empty();
        };
    }

    /**
     * Nem toda linha {@code type=user} é a pessoa falando: a maioria esmagadora carrega
     * apenas blocos {@code tool_result}, que são o retorno das ferramentas que o próprio
     * agente chamou. Medido nos transcripts reais: 13.216 de 14.150 linhas (93%).
     * Tratá-las como pedido novo faria o boneco voltar a ESPERANDO o tempo todo e encheria
     * o balão com saída de comando. Essas linhas contam como o agente seguindo o trabalho,
     * sem fala: devolvem PENSANDO e {@code falaReal} nulo, que o domínio entende como
     * "não sobrescreva a fala atual".
     */
    private static Optional<Leitura> doUsuario(EventoBruto evento) {
        if (soTemRetornoDeFerramenta(evento.payload().path("message").path("content"))) {
            return Optional.of(new Leitura(Atividade.PENSANDO, null, null, null));
        }
        return Optional.of(new Leitura(
                Atividade.ESPERANDO, cortar(textoDoUsuario(evento)), null, null));
    }

    private static boolean soTemRetornoDeFerramenta(JsonNode conteudo) {
        if (!conteudo.isArray() || conteudo.isEmpty()) {
            return false;
        }
        for (JsonNode bloco : conteudo) {
            if (!"tool_result".equals(bloco.path("type").asText(""))) {
                return false;
            }
        }
        return true;
    }

    private static Optional<Leitura> doAssistente(EventoBruto evento) {
        JsonNode conteudo = evento.payload().path("message").path("content");
        if (!conteudo.isArray()) {
            return Optional.empty();
        }
        Leitura ultima = null;
        for (JsonNode bloco : conteudo) {
            String tipo = bloco.path("type").asText("");
            ultima = switch (tipo) {
                case "thinking" -> new Leitura(Atividade.PENSANDO, null, null, null);
                case "text" -> new Leitura(Atividade.FALANDO,
                        cortar(bloco.path("text").asText("")), null, null);
                case "tool_use" -> deFerramenta(bloco);
                default -> ultima;
            };
        }
        return Optional.ofNullable(ultima);
    }

    private static Leitura deFerramenta(JsonNode bloco) {
        String nome = bloco.path("name").asText("");
        if (nome.equals("Agent") || nome.equals("Task")) {
            String tipoAgente = textoOuPadrao(bloco.path("input").path("subagent_type"), "general-purpose");
            String descricao = textoOuPadrao(bloco.path("input").path("description"), nome);
            return new Leitura(Atividade.DESPACHANDO,
                    cortar(tipoAgente + ": " + descricao), tipoAgente, null);
        }
        Atividade atividade = atividadeDe(nome);
        return new Leitura(atividade, cortar(rotuloDe(nome, bloco)), null, null);
    }

    private static Atividade atividadeDe(String nome) {
        if (nome.startsWith("mcp__Claude_Browser") || nome.startsWith("mcp__claude-in-chrome")
                || nome.equals("WebFetch") || nome.equals("WebSearch")) {
            return Atividade.NO_TELEFONE;
        }
        return switch (nome) {
            case "Read", "Grep", "Glob", "NotebookRead" -> Atividade.LENDO;
            case "Write", "Edit", "NotebookEdit" -> Atividade.ESCREVENDO;
            case "Bash", "PowerShell" -> Atividade.RODANDO_COMANDO;
            default -> Atividade.FALANDO;
        };
    }

    private static String rotuloDe(String nome, JsonNode bloco) {
        JsonNode entrada = bloco.path("input");
        if (entrada.hasNonNull("description")) {
            return nome + ": " + entrada.get("description").asText();
        }
        if (entrada.hasNonNull("file_path")) {
            return nome + ": " + entrada.get("file_path").asText();
        }
        return nome;
    }

    private static String textoDoUsuario(EventoBruto evento) {
        JsonNode conteudo = evento.payload().path("message").path("content");
        if (conteudo.isTextual()) {
            return conteudo.asText();
        }
        if (conteudo.isArray()) {
            for (JsonNode bloco : conteudo) {
                if (bloco.path("type").asText("").equals("text")) {
                    return bloco.path("text").asText("");
                }
            }
        }
        return textoOuPadrao(evento.payload().path("content"), "nova tarefa");
    }

    private static String textoOuPadrao(JsonNode no, String padrao) {
        if (no == null || no.isMissingNode() || no.isNull()) {
            return padrao;
        }
        String texto = no.asText();
        return texto.isBlank() ? padrao : texto;
    }

    private static String cortar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.replaceAll("\\s+", " ").trim();
        if (limpo.length() <= LIMITE_FALA) {
            return limpo;
        }
        int corte = Character.isHighSurrogate(limpo.charAt(LIMITE_FALA - 1))
                ? LIMITE_FALA - 1
                : LIMITE_FALA;
        return limpo.substring(0, corte) + "…";
    }
}
