package br.edu.facens.agent.recomendacao;

public class BuscaIndisponivelException extends RuntimeException {

    public BuscaIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public BuscaIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
