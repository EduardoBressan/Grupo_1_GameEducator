package br.edu.facens.agent.agente.adapter.http;

import br.edu.facens.agent.agente.PropostaDeAcao;
import br.edu.facens.agent.agente.RepositorioDePropostas;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// RF04: guarda as propostas em memoria (limitacao declarada: reiniciar o agent-service perde as pendentes;
// como elas valem 10 minutos e nao executaram nada, a perda e segura).
@Component
public class RepositorioDePropostasEmMemoria implements RepositorioDePropostas {

    private static final int LIMITE = 1000;

    private final Map<String, PropostaDeAcao> propostas = new ConcurrentHashMap<>();

    @Override
    public void salvar(PropostaDeAcao proposta) {
        if (propostas.size() >= LIMITE && !propostas.containsKey(proposta.getId())) {
            // Descarta as mais antigas ja decididas para nao crescer sem limite.
            propostas.values().stream()
                    .filter(p -> p.getStatus().terminal())
                    .sorted(Comparator.comparing(PropostaDeAcao::getCriadaEm))
                    .limit(LIMITE / 2L)
                    .forEach(p -> propostas.remove(p.getId()));
        }
        propostas.put(proposta.getId(), proposta);
    }

    @Override
    public Optional<PropostaDeAcao> buscar(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(propostas.get(id));
    }

    @Override
    public List<PropostaDeAcao> doUsuario(String email) {
        List<PropostaDeAcao> minhas = new ArrayList<>(propostas.values().stream()
                .filter(p -> p.getEmailDoUsuario().equals(email))
                .toList());
        minhas.sort(Comparator.comparing(PropostaDeAcao::getCriadaEm).reversed());
        return minhas;
    }
}
