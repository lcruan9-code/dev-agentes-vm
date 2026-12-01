package br.com.lcsistemas.office.cena;

import br.com.lcsistemas.office.app.Config;
import br.com.lcsistemas.office.mundo.Atividade;
import br.com.lcsistemas.office.mundo.Predio;
import br.com.lcsistemas.office.mundo.PublicadorMundo;
import br.com.lcsistemas.office.mundo.Sala;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.plugins.gltf.GlbLoader;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Desenha o retrato publicado pelo mundo. Não abre arquivo nem interpreta transcript. */
public class AplicacaoEscritorio extends SimpleApplication {

    private static final String ACAO_FILTRO = "lc-office-filtro";

    private final PublicadorMundo publicador;
    private final BooleanSupplier haFalhas;
    private final Node noDoAndar = new Node("andar");
    private Predio ultimoDesenhado;
    private boolean sujo = true;
    private boolean somenteAtivas;
    private PainelHud painel;
    private SeletorPorClique.Selecao selecionado;
    private BitmapText textoFiltro;
    private BitmapText textoFalhas;
    private ScreenshotAppState capturaAutomatica;
    private int quadroDaCaptura;
    private boolean encerrarAposCaptura;
    private int quadros;

    public AplicacaoEscritorio(PublicadorMundo publicador) {
        this(publicador, () -> false);
    }

    public AplicacaoEscritorio(PublicadorMundo publicador, BooleanSupplier haFalhas) {
        this.publicador = publicador;
        this.haFalhas = haFalhas;
    }

    @Override
    public void simpleInitApp() {
        assetManager.registerLoader(GlbLoader.class, "glb");
        viewPort.setBackgroundColor(new ColorRGBA(0.06f, 0.07f, 0.10f, 1f));
        flyCam.setMoveSpeed(18f);
        flyCam.setDragToRotate(true);
        // Enquadra o andar inteiro: 4 colunas de salas a 7,5 de distância, até 3 filas.
        cam.setLocation(new Vector3f(11f, 17f, 26f));
        cam.lookAt(new Vector3f(11f, 0.5f, 5f), Vector3f.UNIT_Y);
        setDisplayStatView(false);

        DirectionalLight sol = new DirectionalLight();
        sol.setDirection(new Vector3f(-0.5f, -1f, -0.3f).normalizeLocal());
        rootNode.addLight(sol);
        rootNode.addLight(new AmbientLight(ColorRGBA.White.mult(0.45f)));
        rootNode.attachChild(noDoAndar);

        inicializarHud();
        configurarCapturaAutomatica();
    }

    /**
     * Captura de conferência, desligada por padrão. Serve para verificar a cena sem depender
     * de alguém olhando a tela: o jME grava apenas o quadro que ele mesmo renderizou, nunca
     * a área de trabalho do usuário.
     *
     * <p>Ligue com {@code -Dlcoffice.captura=docs/capturas/}. Opcionais:
     * {@code lcoffice.capturaNome} (padrão {@code escritorio}),
     * {@code lcoffice.capturaQuadro} (padrão 600, cerca de 10 s a 60 quadros por segundo,
     * tempo suficiente para o leitor completar algumas coletas) e
     * {@code lcoffice.capturaEncerrar=true} para a janela se fechar sozinha depois.
     */
    private void configurarCapturaAutomatica() {
        String pasta = System.getProperty("lcoffice.captura");
        if (pasta == null || pasta.isBlank()) {
            return;
        }
        String nome = System.getProperty("lcoffice.capturaNome", "escritorio");
        quadroDaCaptura = Integer.getInteger("lcoffice.capturaQuadro", 600);
        encerrarAposCaptura = Boolean.getBoolean("lcoffice.capturaEncerrar");
        capturaAutomatica = new ScreenshotAppState(pasta, nome);
        stateManager.attach(capturaAutomatica);
    }

    private void avancarCapturaAutomatica() {
        if (capturaAutomatica == null) {
            return;
        }
        quadros++;
        if (quadros == quadroDaCaptura) {
            capturaAutomatica.takeScreenshot();
        } else if (encerrarAposCaptura && quadros == quadroDaCaptura + 30) {
            stop();
        }
    }

    private void inicializarHud() {
        painel = new PainelHud(assetManager, settings.getWidth(), settings.getHeight());
        guiNode.attachChild(painel.raiz());

        BitmapFont fonte = assetManager.loadFont("Interface/Fonts/Default.fnt");
        textoFiltro = new BitmapText(fonte);
        textoFiltro.setSize(14f);
        textoFiltro.setColor(new ColorRGBA(0.85f, 0.88f, 0.95f, 1f));
        textoFiltro.setText("[F] Mostrar: todas as salas");
        textoFiltro.setLocalTranslation(16f, settings.getHeight() - 16f, 0f);
        guiNode.attachChild(textoFiltro);

        textoFalhas = new BitmapText(fonte);
        textoFalhas.setSize(14f);
        textoFalhas.setColor(new ColorRGBA(1f, 0.55f, 0.35f, 1f));
        textoFalhas.setText("Ha falhas de leitura em sessoes");
        textoFalhas.setLocalTranslation(16f, settings.getHeight() - 38f, 0f);
        textoFalhas.setCullHint(CullHint.Always);
        guiNode.attachChild(textoFalhas);

        SeletorPorClique.instalar(inputManager, cam, noDoAndar,
                this::selecionar,
                () -> selecionar(null));

        inputManager.addMapping(ACAO_FILTRO, new KeyTrigger(KeyInput.KEY_F));
        inputManager.addListener((ActionListener) (nome, pressionado, tpf) -> {
            if (!pressionado) {
                alternarSomenteAtivas();
            }
        }, ACAO_FILTRO);
    }

    protected void selecionar(SeletorPorClique.Selecao nova) {
        selecionado = nova;
        if (nova == null) {
            if (painel != null) {
                painel.esconder();
            }
        } else {
            atualizarPainel(publicador.ultimo());
        }
    }

    protected void alternarSomenteAtivas() {
        somenteAtivas = !somenteAtivas;
        if (textoFiltro != null) {
            textoFiltro.setText(somenteAtivas
                    ? "[F] Mostrar: somente ativas"
                    : "[F] Mostrar: todas as salas");
        }
        marcarSujo();
    }

    @Override
    public void simpleUpdate(float tpf) {
        avancarCapturaAutomatica();
        if (textoFalhas != null) {
            textoFalhas.setCullHint(haFalhas.getAsBoolean() ? CullHint.Never : CullHint.Always);
        }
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
        if (!predio.andares().isEmpty()) {
            List<Sala> salas = salasVisiveis(predio);
            for (int i = 0; i < salas.size(); i++) {
                noDoAndar.attachChild(MontadorSala.montar(assetManager, salas.get(i), i));
            }
        }
        atualizarPainel(predio);
    }

    private void atualizarPainel(Predio predio) {
        if (painel == null || selecionado == null) {
            return;
        }
        predio.andares().stream()
                .flatMap(a -> a.salas().stream())
                .filter(s -> s.sessaoId().equals(selecionado.sessaoId()))
                .filter(s -> !somenteAtivas || temAlguemAtivo(s))
                .flatMap(s -> s.trabalhadores().stream())
                .filter(t -> t.id().equals(selecionado.trabalhadorId()))
                .findFirst()
                .ifPresentOrElse(painel::mostrar, painel::esconder);
    }

    protected List<Sala> salasVisiveis(Predio predio) {
        return predio.andares().stream()
                .flatMap(a -> a.salas().stream())
                .filter(s -> !somenteAtivas || temAlguemAtivo(s))
                .sorted(Comparator.comparing(Sala::ultimoEvento).reversed())
                .limit(Config.MAXIMO_DE_SALAS_VISIVEIS)
                .toList();
    }

    private static boolean temAlguemAtivo(Sala sala) {
        return sala.trabalhadores().stream()
                .anyMatch(t -> t.atividade() != Atividade.OCIOSO);
    }

    /** Usado pelo seletor de clique. */
    public Node andar() {
        return noDoAndar;
    }
}
