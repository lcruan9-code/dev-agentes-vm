package br.com.lcsistemas.office.leitor;

/** Tipos de linha que o escritório entende. */
public enum TipoEvento {
    USUARIO, ASSISTENTE, TITULO, SISTEMA, CUSTO, FERRAMENTAS_USADAS, FILA, DESCONHECIDO;

    static TipoEvento de(String bruto) {
        return switch (bruto == null ? "" : bruto) {
            case "user" -> USUARIO;
            case "assistant" -> ASSISTENTE;
            case "custom-title", "ai-title", "agent-name" -> TITULO;
            case "system" -> SISTEMA;
            case "cost-state" -> CUSTO;
            case "tools-used" -> FERRAMENTAS_USADAS;
            case "queue-operation" -> FILA;
            default -> DESCONHECIDO;
        };
    }
}
