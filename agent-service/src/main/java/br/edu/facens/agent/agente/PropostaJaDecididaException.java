package br.edu.facens.agent.agente;

public class PropostaJaDecididaException extends RuntimeException {

    public PropostaJaDecididaException(String id, StatusDaProposta status) {
        super("A proposta " + id + " ja foi decidida (" + status + ").");
    }
}
