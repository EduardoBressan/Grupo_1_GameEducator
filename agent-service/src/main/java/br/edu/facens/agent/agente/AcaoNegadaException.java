package br.edu.facens.agent.agente;

// RNF03: a proposta pertence a outro usuario, ou o papel nao permite a acao.
public class AcaoNegadaException extends RuntimeException {

    public AcaoNegadaException(String mensagem) {
        super(mensagem);
    }
}
