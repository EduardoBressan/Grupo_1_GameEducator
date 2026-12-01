package com.example.grupo_1_gameeducator.treinamento;

import java.util.List;

// AF (RF05/RNF02): porta de entrada do modulo Treinamento.
// solicitar() SEMPRE aceita: grava como PENDENTE e tenta publicar. Se o broker ou o worker estiverem
// fora, o pedido fica gravado e e reenviado depois; o usuario nunca recebe erro por causa do ML.
public interface TreinamentoApi {

    SolicitacaoTreinamento solicitar(String solicitadoPor, Integer semente, boolean simularFalha);

    SolicitacaoTreinamento consultar(String id);

    List<SolicitacaoTreinamento> listar();

    // Chamado quando chega uma mensagem de ml.training.results. Idempotente; id desconhecido e ignorado.
    void registrarResultado(ResultadoDeTreinamento resultado);

    // Republica os pedidos que o broker ainda nao aceitou, criados ha mais de 'minimoSegundos' segundos. Devolve quantos reenviou.
    int reenviarPendentes(long minimoSegundos);
}
