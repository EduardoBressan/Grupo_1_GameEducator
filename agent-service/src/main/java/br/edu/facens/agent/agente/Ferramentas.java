package br.edu.facens.agent.agente;

// RF04: as ferramentas que o agente pode usar, descritas SEM nenhuma anotacao de framework.
// Leitura e livre; as duas ultimas nao executam nada: criam uma proposta que o usuario precisa autorizar.
// O adapter de LLM e que expoe estes metodos como "tools" para o modelo.
public interface Ferramentas {

    String listarCursos();

    String minhasMatriculas();

    String proporMatricula(Long cursoId);

    String proporTreinamentoDoModelo();
}
