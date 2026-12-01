package br.com.lcsistemas.office.app;

import java.nio.file.Path;
import java.time.Duration;

/** Parâmetros do app num lugar só. */
public final class Config {

    public static final Duration JANELA_PADRAO = Duration.ofHours(24);
    public static final Duration OCIOSO_PADRAO = Duration.ofMinutes(10);
    public static final Duration INTERVALO_PADRAO = Duration.ofMillis(500);
    public static final Duration INTERVALO_DESCOBERTA = Duration.ofSeconds(3);
    public static final int ULTIMAS_LINHAS = 80;
    public static final int MAXIMO_DE_SALAS_VISIVEIS = 12;

    private Config() {
    }

    /** Pasta de projetos do Claude Code; pode ser trocada por -Dlcoffice.raiz=... */
    public static Path raizPadrao() {
        String informada = System.getProperty("lcoffice.raiz");
        if (informada != null && !informada.isBlank()) {
            return Path.of(informada);
        }
        return Path.of(System.getProperty("user.home"), ".claude", "projects");
    }
}
