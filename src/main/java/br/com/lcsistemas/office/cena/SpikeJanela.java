package br.com.lcsistemas.office.cena;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Spatial;
import com.jme3.scene.plugins.gltf.GlbLoader;
import com.jme3.system.AppSettings;

/** Protótipo descartável: prova que a janela abre, carrega .glb e roda fluido. */
public final class SpikeJanela extends SimpleApplication {

    public static void main(String[] args) {
        SpikeJanela app = new SpikeJanela();
        AppSettings cfg = new AppSettings(true);
        cfg.setTitle("LC OFFICE - spike");
        cfg.setResolution(1280, 800);
        app.setSettings(cfg);
        app.setShowSettings(false);
        app.start();
    }

    private static final int QUADRO_CAPTURA = 120;
    private static final int QUADRO_FIM = 180;

    private ScreenshotAppState captura;
    private int quadros;

    @Override
    public void simpleUpdate(float tpf) {
        quadros++;
        if (quadros == QUADRO_CAPTURA) {
            captura.takeScreenshot();
        } else if (quadros == QUADRO_FIM) {
            System.out.println("QUADROS_POR_SEGUNDO=" + getTimer().getFrameRate());
            stop();
        }
    }

    @Override
    public void simpleInitApp() {
        captura = new ScreenshotAppState(".superpowers/sdd/", "spike-captura");
        stateManager.attach(captura);
        assetManager.registerLoader(GlbLoader.class, "glb");
        viewPort.setBackgroundColor(new ColorRGBA(0.08f, 0.09f, 0.12f, 1f));
        flyCam.setMoveSpeed(12f);
        cam.setLocation(new Vector3f(3f, 3f, 5f));
        cam.lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        Spatial mesa = assetManager.loadModel("office-assets/models/furniture/desk.glb");
        rootNode.attachChild(mesa);

        DirectionalLight sol = new DirectionalLight();
        sol.setDirection(new Vector3f(-0.5f, -1f, -0.3f).normalizeLocal());
        rootNode.addLight(sol);
        rootNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.4f)));
    }
}
