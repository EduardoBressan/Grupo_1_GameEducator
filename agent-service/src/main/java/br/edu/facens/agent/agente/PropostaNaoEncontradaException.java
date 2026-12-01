package br.edu.facens.agent.agente;

public class PropostaNaoEncontradaException extends RuntimeException {

    public PropostaNaoEncontradaException(String id) {
        super("Proposta nao encontrada: " + id);
    }
}
