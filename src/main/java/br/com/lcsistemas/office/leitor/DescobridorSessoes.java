package br.com.lcsistemas.office.leitor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Varre a pasta de projetos do Claude Code e lista os arquivos dentro da janela de tempo. */
public final class DescobridorSessoes {

    private DescobridorSessoes() {
    }

    public static List<FonteSessao> descobrir(Path raiz, Duration janela, Instant agora) {
        if (!Files.isDirectory(raiz)) {
            return List.of();
        }
        Instant corte = agora.minus(janela);
        List<FonteSessao> fontes = new ArrayList<>();
        try (Stream<Path> projetos = Files.list(raiz)) {
            projetos.filter(Files::isDirectory).forEach(projeto -> {
                fontes.addAll(principaisDe(projeto, corte));
                fontes.addAll(subagentesDe(projeto, corte));
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(fontes);
    }

    private static List<FonteSessao> principaisDe(Path projeto, Instant corte) {
        try (Stream<Path> arquivos = Files.list(projeto)) {
            return arquivos
                    .filter(a -> a.getFileName().toString().endsWith(".jsonl"))
                    .filter(a -> dentroDaJanela(a, corte))
                    .map(a -> new FonteSessao(
                            a,
                            projeto.getFileName().toString(),
                            semExtensao(a),
                            Origem.PRINCIPAL,
                            null,
                            modificadoEm(a)))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private static List<FonteSessao> subagentesDe(Path projeto, Instant corte) {
        List<FonteSessao> fontes = new ArrayList<>();
        try (Stream<Path> sessoes = Files.list(projeto)) {
            sessoes.filter(Files::isDirectory).forEach(pastaSessao -> {
                Path subagentes = pastaSessao.resolve("subagents");
                if (!Files.isDirectory(subagentes)) {
                    return;
                }
                try (Stream<Path> arquivos = Files.list(subagentes)) {
                    arquivos.filter(a -> a.getFileName().toString().endsWith(".jsonl"))
                            .filter(a -> dentroDaJanela(a, corte))
                            .forEach(a -> fontes.add(new FonteSessao(
                                    a,
                                    projeto.getFileName().toString(),
                                    pastaSessao.getFileName().toString(),
                                    Origem.SUBAGENTE,
                                    semExtensao(a),
                                    modificadoEm(a))));
                } catch (IOException ignorado) {
                    // pasta sumiu entre a listagem e a leitura: ignora
                }
            });
        } catch (IOException e) {
            return List.of();
        }
        return fontes;
    }

    private static boolean dentroDaJanela(Path arquivo, Instant corte) {
        return modificadoEm(arquivo).isAfter(corte);
    }

    private static Instant modificadoEm(Path arquivo) {
        try {
            return Files.getLastModifiedTime(arquivo).toInstant();
        } catch (IOException e) {
            return Instant.EPOCH;
        }
    }

    private static String semExtensao(Path arquivo) {
        String nome = arquivo.getFileName().toString();
        return nome.substring(0, nome.length() - ".jsonl".length());
    }
}
