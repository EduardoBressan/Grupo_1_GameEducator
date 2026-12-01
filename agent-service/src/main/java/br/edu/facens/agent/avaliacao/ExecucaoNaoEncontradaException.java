package br.edu.facens.agent.avaliacao;

// Tambem usada quando a execucao existe mas e de outro usuario: responde 404, nunca 403.
// Assim ninguem descobre que a execucao existe (mesma regra das propostas do agente, RNF03).
public class ExecucaoNaoEncontradaException extends RuntimeException {

    public ExecucaoNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}
