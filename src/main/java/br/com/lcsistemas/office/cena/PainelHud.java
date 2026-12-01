package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.EventoResumo;
import br.com.lcsistemas.office.mundo.Trabalhador;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.font.Rectangle;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.shape.Quad;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Painel lateral desenhado no guiNode: sem Swing, sem Lemur. */
public final class PainelHud {

    private static final int LARGURA = 420;
    private static final int LINHAS = 50;
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private final Node raiz = new Node("painel");
    private final BitmapText corpo;

    public PainelHud(AssetManager assetManager, int larguraTela, int alturaTela) {
        Geometry fundo = new Geometry("fundo-painel", new Quad(LARGURA, alturaTela - 80f));
        Material material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", new ColorRGBA(0f, 0f, 0f, 0.78f));
        material.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        fundo.setMaterial(material);
        fundo.setQueueBucket(Bucket.Gui);
        raiz.attachChild(fundo);

        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        corpo = new BitmapText(fonte);
        corpo.setSize(14f);
        corpo.setColor(ColorRGBA.White);
        corpo.setBox(new Rectangle(12, alturaTela - 100f, LARGURA - 24f, alturaTela - 120f));
        corpo.setLocalTranslation(0f, 0f, 1f);
        raiz.attachChild(corpo);

        raiz.setLocalTranslation(larguraTela - LARGURA - 20f, 40f, 0f);
        raiz.setCullHint(CullHint.Always);
    }

    public Node raiz() {
        return raiz;
    }

    public void mostrar(Trabalhador trabalhador) {
        StringBuilder texto = new StringBuilder();
        texto.append(trabalhador.nome()).append("  [").append(trabalhador.papel()).append("]\n");
        texto.append("agora: ").append(trabalhador.atividade()).append("\n\n");

        List<EventoResumo> historico = trabalhador.historico();
        int inicio = Math.max(0, historico.size() - LINHAS);
        for (EventoResumo resumo : historico.subList(inicio, historico.size())) {
            String hora = resumo.momento() == null ? "--:--:--" : HORA.format(resumo.momento());
            texto.append(hora)
                    .append("  ")
                    .append(resumo.atividade())
                    .append(resumo.texto() == null ? "" : "  " + resumo.texto())
                    .append('\n');
        }
        corpo.setText(texto.toString());
        raiz.setCullHint(CullHint.Never);
    }

    public void esconder() {
        raiz.setCullHint(CullHint.Always);
    }
}
