package br.edu.facens.agent.avaliacao;

// Pedido que nao da para avaliar (sem contexto, referencia grande demais, avaliacao ja em andamento).
public class AvaliacaoInvalidaException extends RuntimeException {

    public AvaliacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
