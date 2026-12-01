package br.edu.facens.agent.agente;

import java.util.List;
import java.util.Optional;

// RF04: porta de saida para guardar as propostas. Hoje em memoria (limitacao declarada).
public interface RepositorioDePropostas {

    void salvar(PropostaDeAcao proposta);

    Optional<PropostaDeAcao> buscar(String id);

    // Propostas do usuario informado, mais recentes primeiro.
    List<PropostaDeAcao> doUsuario(String email);
}
