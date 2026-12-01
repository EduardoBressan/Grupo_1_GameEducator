package br.edu.facens.agent.recomendacao;

// RNF03: o colaborador tentou obter recomendacao de OUTRO colaborador.
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
