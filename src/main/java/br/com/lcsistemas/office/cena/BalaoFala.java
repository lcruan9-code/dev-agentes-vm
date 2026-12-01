package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.mundo.Fala;
import br.com.lcsistemas.office.mundo.TipoFala;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.control.BillboardControl;
import com.jme3.scene.shape.Quad;
import java.util.ArrayList;
import java.util.List;

/** Balão branco para fala real, cinza para papo de ambiente. */
public final class BalaoFala {

    private static final float LARGURA = 1.9f;
    private static final float ALTURA = 0.8f;
    private static final int COLUNAS = 17;
    private static final int MAX_LINHAS = 3;

    private BalaoFala() {
    }

    /**
     * O texto vem do transcript em Markdown. Na cena ele é lido de relance, a dois metros
     * de distância: marcação crua ({@code **negrito**}, {@code ## título}, crase) só rouba
     * espaço e polui. O painel lateral continua mostrando o texto como veio.
     */
    static String semMarcacao(String texto) {
        if (texto == null) {
            return "";
        }
        return texto
                .replace("```", " ")
                .replace("**", "")
                .replace("`", "")
                .replaceAll("(?m)^\\s*#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[-*]\\s+", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static Node criar(AssetManager assetManager, Fala fala) {
        Node no = new Node("balao");

        Geometry fundo = new Geometry("fundo", new Quad(LARGURA, ALTURA));
        Material material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", fala.tipo() == TipoFala.REAL
                ? new ColorRGBA(0.96f, 0.96f, 0.96f, 1f)
                : new ColorRGBA(0.55f, 0.55f, 0.58f, 1f));
        fundo.setMaterial(material);
        fundo.setLocalTranslation(-LARGURA / 2f, 0f, 0f);
        no.attachChild(fundo);

        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        BitmapText texto = new BitmapText(fonte);
        texto.setSize(0.19f);
        texto.setColor(fala.tipo() == TipoFala.REAL
                ? ColorRGBA.Black
                : new ColorRGBA(0.95f, 0.95f, 0.95f, 1f));
        String bruto = semMarcacao(fala.texto());
        String conteudo = fala.tipo() == TipoFala.REAL ? bruto : "~ " + bruto;
        texto.setText(quebrar(conteudo));
        texto.setQueueBucket(Bucket.Transparent);
        texto.setLocalTranslation(-LARGURA / 2f + 0.1f, ALTURA - 0.1f, 0.03f);
        no.attachChild(texto);

        no.setLocalTranslation(0, 1.85f, 0);
        no.addControl(new BillboardControl());
        return no;
    }

    private static String quebrar(String texto) {
        List<String> linhas = new ArrayList<>();
        String restante = texto.replaceAll("\\s+", " ").trim();
        while (!restante.isEmpty() && linhas.size() < MAX_LINHAS) {
            if (restante.length() <= COLUNAS) {
                linhas.add(restante);
                break;
            }
            if (linhas.size() == MAX_LINHAS - 1) {
                linhas.add(restante.substring(0, COLUNAS - 1) + "...");
                break;
            }
            int corte = restante.lastIndexOf(' ', COLUNAS);
            if (corte <= 0) {
                corte = COLUNAS;
            }
            linhas.add(restante.substring(0, corte).trim());
            restante = restante.substring(corte).trim();
        }
        return String.join("\n", linhas);
    }
}
