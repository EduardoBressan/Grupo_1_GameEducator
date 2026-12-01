package com.example.grupo_1_gameeducator.treinamento;

// AF (RF05/RNF02): porta de saida de mensageria. Hoje o adapter publica em ml.training.requests (RabbitMQ).
// Se o broker nao aceitar a mensagem, lanca PublicacaoIndisponivelException.
public interface PublicadorDePedidos {

    void publicar(SolicitacaoTreinamento solicitacao);
}
