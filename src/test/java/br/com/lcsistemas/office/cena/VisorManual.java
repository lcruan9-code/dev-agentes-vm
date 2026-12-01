package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Andar;
import br.com.lcsistemas.office.mundo.Atividade;
import br.com.lcsistemas.office.mundo.Fala;
import br.com.lcsistemas.office.mundo.Predio;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import br.com.lcsistemas.office.mundo.Sala;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.system.AppSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** Abre a janela com um prédio de mentira, tira captura automática no quadro 120 e encerra no 180. */
public final class VisorManual {

    private static final int QUADRO_CAPTURA = 120;
    private static final int QUADRO_FIM = 180;

    public static void main(String[] args) throws IOException {
        Files.createDirectories(Path.of("docs/capturas"));

        Instant agora = Instant.now();
        Trabalhador principal = Trabalhador.principal(agora)
                .com(Atividade.RODANDO_COMANDO, Fala.real("Bash: mvn -q test", agora), agora);
        Trabalhador sub = Trabalhador.subagente("agent-a7", "web-fetch", agora)
                .com(Atividade.LENDO, Fala.real("Read: pom.xml", agora), agora);
        Trabalhador ocioso = Trabalhador.principal(agora).comAtividade(Atividade.OCIOSO);

        Sala sala1 = new Sala("s1", "Projeto A: ajuste no importador", agora, List.of(principal, sub));
        Sala sala2 = new Sala("s2", "Projeto B: correcao do fluxo", agora, List.of(ocioso));
        Predio predio = new Predio(agora, List.of(new Andar("C--PROJETOS", "C:\\PROJETOS",
                List.of(sala1, sala2))));

        PublicadorMundo publicador = new PublicadorMundo();
        publicador.publicar(predio);

        AplicacaoEscritorio app = new AplicacaoEscritorio(publicador);
        ScreenshotAppState captura = new ScreenshotAppState("docs/capturas/", "fase1-sala");
        app.getStateManager().attach(captura);
        app.getStateManager().attach(new BaseAppState() {
            private int quadros;

            @Override
            protected void initialize(Application application) {
            }

            @Override
            protected void cleanup(Application application) {
            }

            @Override
            protected void onEnable() {
            }

            @Override
            protected void onDisable() {
            }

            @Override
            public void update(float tpf) {
                quadros++;
                if (quadros == QUADRO_CAPTURA) {
                    captura.takeScreenshot();
                } else if (quadros == QUADRO_FIM) {
                    System.out.println("QUADROS_POR_SEGUNDO=" + getApplication().getTimer().getFrameRate());
                    getApplication().stop();
                }
            }
        });

        AppSettings cfg = new AppSettings(true);
        cfg.setTitle("LC OFFICE - visor manual");
        cfg.setResolution(1600, 900);
        app.setSettings(cfg);
        app.setShowSettings(false);
        app.start();
    }
}
