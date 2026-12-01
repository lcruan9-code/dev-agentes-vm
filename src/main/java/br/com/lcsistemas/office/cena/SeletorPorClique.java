package br.com.lcsistemas.office.cena;

import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.input.InputManager;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.Optional;
import java.util.function.Consumer;

/** Resolve o clique do mouse no trabalhador mais próximo, ignorando arrastes de câmera. */
public final class SeletorPorClique {

    public record Selecao(String sessaoId, String trabalhadorId) {}

    private static final String ACAO = "lc-office-selecionar";
    private static final float DISTANCIA_ARRASTE = 6f;

    private SeletorPorClique() {
    }

    public static void instalar(InputManager inputManager, Camera camera, Node alvo,
                                Consumer<Selecao> aoSelecionar, Runnable aoLimpar) {
        inputManager.addMapping(ACAO, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        Vector2f[] inicioClique = { null };
        ActionListener ouvinte = (nome, pressionado, tpf) -> {
            Vector2f cursor = inputManager.getCursorPosition();
            if (pressionado) {
                inicioClique[0] = cursor.clone();
                return;
            }
            if (inicioClique[0] != null && inicioClique[0].distance(cursor) > DISTANCIA_ARRASTE) {
                return;
            }
            Optional<Selecao> selecao = selecaoSob(cursor, camera, alvo);
            if (selecao.isPresent()) {
                aoSelecionar.accept(selecao.get());
            } else {
                aoLimpar.run();
            }
        };
        inputManager.addListener(ouvinte, ACAO);
    }

    private static Optional<Selecao> selecaoSob(Vector2f cursor, Camera camera, Node alvo) {
        Vector3f origem = camera.getWorldCoordinates(cursor, 0f);
        Vector3f destino = camera.getWorldCoordinates(cursor, 1f);
        Ray raio = new Ray(origem, destino.subtract(origem).normalizeLocal());

        CollisionResults resultados = new CollisionResults();
        alvo.collideWith(raio, resultados);
        if (resultados.size() == 0) {
            return Optional.empty();
        }
        CollisionResult primeiro = resultados.getClosestCollision();
        String trabalhadorId = null;
        String sessaoId = null;
        for (Spatial atual = primeiro.getGeometry(); atual != null; atual = atual.getParent()) {
            if (trabalhadorId == null) {
                Object t = atual.getUserData("trabalhadorId");
                if (t != null) {
                    trabalhadorId = t.toString();
                }
            }
            if (sessaoId == null) {
                Object s = atual.getUserData("sessaoId");
                if (s != null) {
                    sessaoId = s.toString();
                }
            }
            if (trabalhadorId != null && sessaoId != null) {
                return Optional.of(new Selecao(sessaoId, trabalhadorId));
            }
        }
        return Optional.empty();
    }
}
