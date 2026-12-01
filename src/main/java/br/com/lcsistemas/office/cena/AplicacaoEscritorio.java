package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.app.Config;
import br.com.lcsistemas.office.mundo.Predio;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import br.com.lcsistemas.office.mundo.Sala;
import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.plugins.gltf.GlbLoader;
import java.util.Comparator;
import java.util.List;

/** Desenha o retrato publicado pelo mundo. Não abre arquivo nem interpreta transcript. */
public class AplicacaoEscritorio extends SimpleApplication {

    private final PublicadorMundo publicador;
    private final Node noDoAndar = new Node("andar");
    private Predio ultimoDesenhado;
    private boolean sujo = true;

    public AplicacaoEscritorio(PublicadorMundo publicador) {
        this.publicador = publicador;
    }

    @Override
    public void simpleInitApp() {
        assetManager.registerLoader(GlbLoader.class, "glb");
        viewPort.setBackgroundColor(new ColorRGBA(0.06f, 0.07f, 0.10f, 1f));
        flyCam.setMoveSpeed(18f);
        cam.setLocation(new Vector3f(4.5f, 7.5f, 12.5f));
        cam.lookAt(new Vector3f(3.8f, 0.5f, 1.0f), Vector3f.UNIT_Y);

        DirectionalLight sol = new DirectionalLight();
        sol.setDirection(new Vector3f(-0.5f, -1f, -0.3f).normalizeLocal());
        rootNode.addLight(sol);
        rootNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.45f)));
        rootNode.attachChild(noDoAndar);
    }

    @Override
    public void simpleUpdate(float tpf) {
        Predio predio = publicador.ultimo();
        if (!sujo && predio == ultimoDesenhado) {
            return;
        }
        ultimoDesenhado = predio;
        sujo = false;
        redesenhar(predio);
    }

    protected void marcarSujo() {
        sujo = true;
    }

    protected void redesenhar(Predio predio) {
        noDoAndar.detachAllChildren();
        if (predio.andares().isEmpty()) {
            return;
        }
        List<Sala> salas = salasVisiveis(predio);
        for (int i = 0; i < salas.size(); i++) {
            noDoAndar.attachChild(MontadorSala.montar(assetManager, salas.get(i), i));
        }
    }

    protected List<Sala> salasVisiveis(Predio predio) {
        return predio.andares().stream()
                .flatMap(a -> a.salas().stream())
                .sorted(Comparator.comparing(Sala::ultimoEvento).reversed())
                .limit(Config.MAXIMO_DE_SALAS_VISIVEIS)
                .toList();
    }

    /** Usado pelo seletor de clique. */
    public Node andar() {
        return noDoAndar;
    }
}
