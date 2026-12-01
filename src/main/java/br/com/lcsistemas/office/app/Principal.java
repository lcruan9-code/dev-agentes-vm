package br.com.lcsistemas.office.app;

import br.com.lcsistemas.office.cena.AplicacaoEscritorio;
import br.com.lcsistemas.office.leitor.DescobridorSessoes;
import br.com.lcsistemas.office.leitor.LeitorEscritorio;
import br.com.lcsistemas.office.mundo.CicloLeitura;
import br.com.lcsistemas.office.mundo.Mundo;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import com.jme3.system.AppSettings;

/** Sobe o leitor numa thread e a janela 3D na principal. */
public final class Principal {

    private Principal() {
    }

    public static void main(String[] args) {
        PublicadorMundo publicador = new PublicadorMundo();
        CicloLeitura ciclo = new CicloLeitura(
                new LeitorEscritorio(
                        Config.raizPadrao(),
                        Config.JANELA_PADRAO,
                        Config.ULTIMAS_LINHAS,
                        Config.INTERVALO_DESCOBERTA),
                new Mundo(Config.OCIOSO_PADRAO),
                publicador);
        ciclo.iniciar(Config.INTERVALO_PADRAO);
        Runtime.getRuntime().addShutdownHook(new Thread(ciclo::parar));

        AplicacaoEscritorio app = new AplicacaoEscritorio(
                publicador, () -> DescobridorSessoes.falhasAcumuladas() > 0);
        AppSettings cfg = new AppSettings(true);
        cfg.setTitle("LC OFFICE");
        cfg.setResolution(1600, 900);
        app.setSettings(cfg);
        app.setShowSettings(false);
        app.start();
    }
}
