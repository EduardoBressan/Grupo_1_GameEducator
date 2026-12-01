package com.example.grupo_1_gameeducator.treinamento;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

// AF (RF05): porta de saida de persistencia. O modulo nao conhece JPA.
public interface RepositorioDeSolicitacoes {

    SolicitacaoTreinamento salvar(SolicitacaoTreinamento solicitacao);

    // Atualizacao pontual (so o campo 'publicada'): nao sobrescreve o status que o worker possa ter acabado de gravar.
    void marcarPublicada(String id);

    Optional<SolicitacaoTreinamento> buscar(String id);

    // Mais recentes primeiro.
    List<SolicitacaoTreinamento> listar();

    // Ainda nao publicadas no broker, criadas antes do instante dado (candidatas a reenvio).
    List<SolicitacaoTreinamento> naoPublicadasAte(Instant limite);
}
