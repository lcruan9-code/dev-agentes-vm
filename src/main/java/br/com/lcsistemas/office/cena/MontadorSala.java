package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Atividade;
import br.com.lcsistemas.office.mundo.Sala;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.control.BillboardControl;
import com.jme3.scene.shape.Box;

/** Monta uma sala: piso, placa na porta e uma estação de trabalho por trabalhador. */
public final class MontadorSala {

    private static final float LARGURA = 6f;
    private static final float ESPACO_ENTRE_SALAS = 7.5f;
    private static final int SALAS_POR_FILA = 4;
    private static final int ESTACOES_POR_FILA = 3;
    private static final int MAXIMO_DE_ESTACOES = 6;

    private MontadorSala() {
    }

    public static Node montar(AssetManager assetManager, Sala sala, int indice) {
        Node no = new Node("sala-" + sala.sessaoId());
        no.setUserData("sessaoId", sala.sessaoId());
        no.setLocalTranslation(
                (indice % SALAS_POR_FILA) * ESPACO_ENTRE_SALAS,
                0,
                (indice / SALAS_POR_FILA) * ESPACO_ENTRE_SALAS);

        no.attachChild(piso(assetManager, temAlguemAtivo(sala)));
        no.attachChild(placa(assetManager, sala));

        int posicao = 0;
        for (Trabalhador trabalhador : sala.trabalhadores()) {
            if (posicao >= MAXIMO_DE_ESTACOES) {
                break;
            }
            Node estacao = new Node("estacao-" + trabalhador.id());
            int coluna = posicao % ESTACOES_POR_FILA;
            int fila = posicao / ESTACOES_POR_FILA;
            estacao.setLocalTranslation(-2.0f + coluna * 2.0f, 0, -0.7f + fila * 2.0f);

            Spatial mesa = assetManager.loadModel("office-assets/models/furniture/desk.glb");
            estacao.attachChild(mesa);

            Spatial monitor = assetManager.loadModel(
                    "office-assets/models/furniture/computerScreen.glb");
            monitor.setLocalTranslation(0, 0.75f, 0);
            estacao.attachChild(monitor);

            Node boneco = BonecoCapsula.criar(assetManager, trabalhador);
            boneco.setLocalTranslation(0, 0, 0.9f);
            if (trabalhador.fala() != null && trabalhador.fala().texto() != null) {
                Node balao = BalaoFala.criar(assetManager, trabalhador.fala());
                if (posicao % 2 == 1) {
                    balao.move(0, 0.75f, 0);
                }
                boneco.attachChild(balao);
            }
            estacao.attachChild(boneco);

            no.attachChild(estacao);
            posicao++;
        }
        return no;
    }

    private static boolean temAlguemAtivo(Sala sala) {
        return sala.trabalhadores().stream()
                .anyMatch(t -> t.atividade() != Atividade.OCIOSO);
    }

    private static Geometry piso(AssetManager assetManager, boolean aceso) {
        Geometry chao = new Geometry("piso", new Box(LARGURA / 2f, 0.05f, LARGURA / 2f));
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        ColorRGBA cor = aceso
                ? new ColorRGBA(0.82f, 0.80f, 0.76f, 1f)
                : new ColorRGBA(0.22f, 0.22f, 0.25f, 1f);
        material.setColor("Diffuse", cor);
        material.setColor("Ambient", cor.mult(0.6f));
        chao.setMaterial(material);
        chao.setLocalTranslation(0, -0.05f, 0);
        return chao;
    }

    private static Node placa(AssetManager assetManager, Sala sala) {
        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        BitmapText texto = new BitmapText(fonte);
        texto.setSize(0.3f);
        texto.setColor(new ColorRGBA(0.95f, 0.95f, 1f, 1f));
        texto.setText(sala.titulo());
        texto.setLocalTranslation(-texto.getLineWidth() / 2f, 0, 0);

        Node suporte = new Node("placa");
        suporte.attachChild(texto);
        suporte.setLocalTranslation(new Vector3f(0, 3.8f, -LARGURA / 2f));
        suporte.addControl(new BillboardControl());
        return suporte;
    }
}
