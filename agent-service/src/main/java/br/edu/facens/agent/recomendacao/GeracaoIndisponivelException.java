package br.edu.facens.agent.recomendacao;

public class GeracaoIndisponivelException extends RuntimeException {

    public GeracaoIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public GeracaoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
