package br.edu.facens.agent.avaliacao;

// Porta de saida para o avaliador de qualidade (RAGAS). O nucleo nao sabe que e HTTP nem FastAPI.
public interface AvaliadorRagPort {

    // Devolve o identificador da avaliacao; o calculo roda fora, de forma assincrona.
    String iniciar(ExecucaoRag execucao, String referencia);

    ResultadoDaAvaliacao consultar(String avaliacaoId);
}
