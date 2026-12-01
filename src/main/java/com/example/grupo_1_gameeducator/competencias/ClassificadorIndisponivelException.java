package com.example.grupo_1_gameeducator.competencias;

// AF (RNF01): o servico de ML nao respondeu a tempo (fora do ar, lento ou com erro).
public class ClassificadorIndisponivelException extends RuntimeException {

    public ClassificadorIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public ClassificadorIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
