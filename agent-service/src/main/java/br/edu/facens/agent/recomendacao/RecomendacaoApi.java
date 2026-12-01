package br.edu.facens.agent.recomendacao;

import br.edu.facens.agent.seguranca.Sessao;

// RF03: porta de entrada. Lanca AcessoNegadoException / PedidoInvalidoException; nunca erro por causa da IA.
public interface RecomendacaoApi {

    // alunoId nulo = o proprio colaborador da sessao (obrigatorio informar quando e ADMIN).
    Recomendacao recomendar(Sessao sessao, Long alunoId, String objetivo);
}
