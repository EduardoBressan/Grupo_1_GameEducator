package br.edu.facens.agent.agente;

// RF04/RNF03: porta de saida para EXECUTAR a acao aprovada no Core.
// O token vai sempre junto: o Core reavalia a permissao com a identidade do usuario, nao do agente.
public interface AcoesNoCorePort {

    // Devolve uma descricao curta do que aconteceu. Lanca AcaoNoCoreFalhouException em caso de erro.
    String matricular(Long alunoId, Long cursoId, String tokenDoUsuario);

    String solicitarTreinamento(String tokenDoUsuario);
}
