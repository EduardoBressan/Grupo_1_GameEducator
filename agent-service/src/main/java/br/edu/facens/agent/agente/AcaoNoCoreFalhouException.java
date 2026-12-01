package br.edu.facens.agent.agente;

public class AcaoNoCoreFalhouException extends RuntimeException {

    public AcaoNoCoreFalhouException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public AcaoNoCoreFalhouException(String mensagem) {
        super(mensagem);
    }
}
