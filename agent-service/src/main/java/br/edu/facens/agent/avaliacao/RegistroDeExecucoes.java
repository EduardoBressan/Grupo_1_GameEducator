package br.edu.facens.agent.avaliacao;

import java.util.List;
import java.util.Optional;

// Porta de saida: onde ficam as execucoes do RAG e o vinculo com as avaliacoes pedidas.
// O nucleo nao sabe se e memoria, banco ou arquivo.
public interface RegistroDeExecucoes {

    ExecucaoRag registrar(String emailDoUsuario, Long alunoId, String pergunta, List<String> contextos,
                          String resposta, String origem);

    Optional<ExecucaoRag> buscar(String execucaoId);

    List<ExecucaoRag> doUsuario(String emailDoUsuario);

    List<ExecucaoRag> todas();

    // Guarda de quem e a avaliacao, para a consulta do resultado respeitar a regra de dono.
    void vincularAvaliacao(String avaliacaoId, String execucaoId);

    Optional<ExecucaoRag> execucaoDaAvaliacao(String avaliacaoId);
}
