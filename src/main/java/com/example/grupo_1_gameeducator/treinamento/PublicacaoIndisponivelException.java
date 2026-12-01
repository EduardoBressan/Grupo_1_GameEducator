package com.example.grupo_1_gameeducator.treinamento;

public class PublicacaoIndisponivelException extends RuntimeException {

    public PublicacaoIndisponivelException(String mensagem) {
        super(mensagem);
    }

    public PublicacaoIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
