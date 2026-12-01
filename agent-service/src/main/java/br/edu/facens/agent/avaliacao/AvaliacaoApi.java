package br.edu.facens.agent.avaliacao;

import br.edu.facens.agent.seguranca.Sessao;

import java.util.List;

// Porta de entrada do modulo de avaliacao (RAGAS).
public interface AvaliacaoApi {

    // Execucoes do RAG que o usuario pode avaliar (o ADMIN ve todas).
    List<ExecucaoRag> execucoes(Sessao sessao);

    // Inicia a avaliacao e devolve o identificador; referencia vazia = so fidelidade e relevancia.
    String avaliar(Sessao sessao, String execucaoId, String referencia);

    ResultadoDaAvaliacao consultar(Sessao sessao, String avaliacaoId);
}
