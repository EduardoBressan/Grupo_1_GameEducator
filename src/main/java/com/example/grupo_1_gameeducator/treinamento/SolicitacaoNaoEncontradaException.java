package com.example.grupo_1_gameeducator.treinamento;

public class SolicitacaoNaoEncontradaException extends RuntimeException {

    public SolicitacaoNaoEncontradaException(String id) {
        super("Solicitacao de treinamento nao encontrada: " + id);
    }
}
