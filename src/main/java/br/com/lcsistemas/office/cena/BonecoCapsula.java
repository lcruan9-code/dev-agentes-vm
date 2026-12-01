package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Atividade;
import br.com.lcsistemas.office.mundo.Papel;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.control.BillboardControl;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;

/** O trabalhador da fase 1: cápsula com crachá. */
public final class BonecoCapsula {

    private BonecoCapsula() {
    }

    public static Node criar(AssetManager assetManager, Trabalhador trabalhador) {
        Node no = new Node("boneco-" + trabalhador.id());
        no.setUserData("trabalhadorId", trabalhador.id());

        ColorRGBA cor = corDe(trabalhador);
        Material material = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        material.setBoolean("UseMaterialColors", true);
        material.setColor("Diffuse", cor);
        material.setColor("Ambient", cor.mult(0.5f));

        Geometry tronco = new Geometry("tronco", new Cylinder(8, 16, 0.22f, 0.8f, true));
        tronco.setMaterial(material);
        tronco.rotate(FastMath.HALF_PI, 0, 0);
        tronco.setLocalTranslation(0, 0.4f, 0);
        no.attachChild(tronco);

        Geometry cabeca = new Geometry("cabeca", new Sphere(12, 12, 0.2f));
        cabeca.setMaterial(material);
        cabeca.setLocalTranslation(0, 0.95f, 0);
        no.attachChild(cabeca);

        no.attachChild(cracha(assetManager, trabalhador));
        return no;
    }

    private static Node cracha(AssetManager assetManager, Trabalhador trabalhador) {
        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        BitmapText texto = new BitmapText(fonte);
        texto.setSize(0.22f);
        texto.setColor(ColorRGBA.White);
        String nome = trabalhador.nome() == null ? trabalhador.id() : trabalhador.nome();
        texto.setText(nome);
        texto.setQueueBucket(com.jme3.renderer.queue.RenderQueue.Bucket.Transparent);
        texto.setLocalTranslation(-texto.getLineWidth() / 2f, 1.55f, 0);

        Node suporte = new Node("cracha");
        suporte.attachChild(texto);
        suporte.addControl(new BillboardControl());
        return suporte;
    }

    private static ColorRGBA corDe(Trabalhador trabalhador) {
        if (trabalhador.atividade() == Atividade.OCIOSO) {
            return new ColorRGBA(0.35f, 0.35f, 0.40f, 1f);
        }
        return trabalhador.papel() == Papel.PRINCIPAL
                ? new ColorRGBA(0.20f, 0.55f, 0.95f, 1f)
                : new ColorRGBA(0.95f, 0.65f, 0.20f, 1f);
    }
}
