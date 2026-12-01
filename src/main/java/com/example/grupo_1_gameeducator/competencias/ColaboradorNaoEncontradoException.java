package com.example.grupo_1_gameeducator.competencias;

public class ColaboradorNaoEncontradoException extends RuntimeException {

    public ColaboradorNaoEncontradoException(Long alunoId) {
        super("Colaborador nao encontrado: " + alunoId);
    }
}
