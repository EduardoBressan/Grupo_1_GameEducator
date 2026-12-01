package br.edu.facens.agent.avaliacao;

// O servico de avaliacao nao respondeu. Nao derruba o resto: recomendacao e agente seguem funcionando.
public class AvaliadorIndisponivelException extends RuntimeException {

    public AvaliadorIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public AvaliadorIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
