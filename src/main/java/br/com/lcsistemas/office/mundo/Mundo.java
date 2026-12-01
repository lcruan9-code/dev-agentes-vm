package br.com.lcsistemas.office.mundo;

import br.com.lcsistemas.office.leitor.EventoBruto;
import br.com.lcsistemas.office.leitor.Origem;
import br.com.lcsistemas.office.leitor.TipoEvento;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Guarda o estado do escritório e publica um retrato imutável.
 * Só esta classe muda estado; tudo que sai dela é cópia.
 */
public final class Mundo {

    private final Duration tempoParaOcioso;
    private final Map<String, Map<String, SalaEmConstrucao>> andares = new LinkedHashMap<>();
    private Predio retrato = Predio.vazio();
    private boolean sujo = true;
    private Instant relogio = Instant.EPOCH;

    public Mundo(Duration tempoParaOcioso) {
        this.tempoParaOcioso = Objects.requireNonNull(tempoParaOcioso, "tempoParaOcioso nao pode ser nulo");
    }

    public void aplicar(List<EventoBruto> eventos) {
        if (eventos == null || eventos.isEmpty()) {
            return;
        }
        for (EventoBruto evento : eventos) {
            if (evento != null) {
                aplicarUm(evento);
            }
        }
    }

    public void avancarRelogio(Instant agora) {
        Objects.requireNonNull(agora, "agora nao pode ser nulo");
        relogio = agora;
        for (Map<String, SalaEmConstrucao> salas : andares.values()) {
            for (SalaEmConstrucao sala : salas.values()) {
                if (sala.marcarOciosos(agora, tempoParaOcioso)) {
                    sujo = true;
                }
            }
        }
    }

    public Predio retrato() {
        if (!sujo) {
            return retrato;
        }
        List<Andar> lista = new ArrayList<>();
        andares.forEach((id, salas) -> {
            List<Sala> salasProntas = salas.values().stream().map(SalaEmConstrucao::congelar).toList();
            lista.add(new Andar(id, nomeLegivel(id), salasProntas));
        });
        retrato = new Predio(relogio, List.copyOf(lista));
        sujo = false;
        return retrato;
    }

    private void aplicarUm(EventoBruto evento) {
        if (evento.sessaoId() == null || evento.sessaoId().isBlank()
                || evento.projeto() == null || evento.projeto().isBlank()) {
            return;
        }
        if (evento.origem() == Origem.SUBAGENTE
                && (evento.agenteId() == null || evento.agenteId().isBlank())) {
            return;
        }

        if (evento.tipo() == TipoEvento.TITULO) {
            Instant em = momentoEfetivo(evento);
            SalaEmConstrucao sala = salaDe(evento.projeto(), evento.sessaoId(), em);
            if (sala.titulo(tituloDe(evento))) {
                sujo = true;
            }
            return;
        }

        var leituraOpt = RegrasAtividade.interpretar(evento);
        if (leituraOpt.isEmpty()) {
            return;
        }
        Instant em = momentoEfetivo(evento);
        SalaEmConstrucao sala = salaDe(evento.projeto(), evento.sessaoId(), em);
        String quem = evento.origem() == Origem.PRINCIPAL ? "principal" : evento.agenteId();
        sala.aplicar(quem, evento.origem(), leituraOpt.get(), em);
        sujo = true;
    }

    private Instant momentoEfetivo(EventoBruto evento) {
        Instant em = evento.momento() == null ? relogio : evento.momento();
        if (em.isAfter(relogio)) {
            relogio = em;
        }
        return em;
    }

    private SalaEmConstrucao salaDe(String projeto, String sessaoId, Instant em) {
        Map<String, SalaEmConstrucao> salas = andares.computeIfAbsent(projeto, p -> new LinkedHashMap<>());
        SalaEmConstrucao existente = salas.get(sessaoId);
        if (existente != null) {
            return existente;
        }
        SalaEmConstrucao nova = new SalaEmConstrucao(sessaoId, em);
        salas.put(sessaoId, nova);
        sujo = true;
        return nova;
    }

    private static String tituloDe(EventoBruto evento) {
        if (evento.payload() == null) {
            return null;
        }
        for (String campo : List.of("customTitle", "aiTitle", "agentName")) {
            if (evento.payload().hasNonNull(campo)) {
                return evento.payload().get(campo).asText();
            }
        }
        return null;
    }

    private static String nomeLegivel(String idProjeto) {
        return idProjeto.replace("--", ":\\").replace('-', '\\');
    }

    /** Estado mutável interno; nunca escapa. */
    private static final class SalaEmConstrucao {
        private final String sessaoId;
        private final Map<String, Trabalhador> trabalhadores = new LinkedHashMap<>();
        private String titulo;
        private Instant ultimoEvento;

        SalaEmConstrucao(String sessaoId, Instant em) {
            this.sessaoId = sessaoId;
            this.titulo = sessaoId;
            this.ultimoEvento = em;
            trabalhadores.put("principal", Trabalhador.principal(em));
        }

        boolean titulo(String novo) {
            if (novo != null && !novo.isBlank() && !novo.equals(this.titulo)) {
                this.titulo = novo;
                return true;
            }
            return false;
        }

        void aplicar(String quem, Origem origem, RegrasAtividade.Leitura leitura, Instant em) {
            Trabalhador atual = trabalhadores.computeIfAbsent(quem, id ->
                    origem == Origem.PRINCIPAL
                            ? Trabalhador.principal(em)
                            : Trabalhador.subagente(id, id, em));
            Fala fala = leitura.falaReal() == null ? null : Fala.real(leitura.falaReal(), em);
            trabalhadores.put(quem, atual.com(leitura.atividade(), fala, em));
            if (leitura.subagenteDespachado() != null) {
                String id = "despachado-" + leitura.subagenteDespachado();
                trabalhadores.putIfAbsent(id,
                        Trabalhador.subagente(id, leitura.subagenteDespachado(), em));
            }
            if (em.isAfter(ultimoEvento)) {
                ultimoEvento = em;
            }
        }

        boolean marcarOciosos(Instant agora, Duration limite) {
            boolean mudou = false;
            for (Map.Entry<String, Trabalhador> entrada : trabalhadores.entrySet()) {
                Trabalhador t = entrada.getValue();
                boolean passouDoTempo = t.ultimoEvento() != null
                        && t.ultimoEvento().plus(limite).isBefore(agora);
                if (passouDoTempo && t.atividade() != Atividade.OCIOSO) {
                    entrada.setValue(t.comAtividade(Atividade.OCIOSO));
                    mudou = true;
                }
            }
            return mudou;
        }

        Sala congelar() {
            return new Sala(sessaoId, titulo, ultimoEvento, List.copyOf(trabalhadores.values()));
        }
    }
}
