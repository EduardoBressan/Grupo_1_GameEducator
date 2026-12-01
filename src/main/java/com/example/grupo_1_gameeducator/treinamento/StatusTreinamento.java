package com.example.grupo_1_gameeducator.treinamento;

public enum StatusTreinamento {
    PENDENTE,      // aceito e gravado; ainda nao chegou ao worker (ex.: worker parado, broker fora)
    EM_EXECUCAO,   // o worker comecou
    CONCLUIDO,
    FALHOU;

    public boolean terminal() {
        return this == CONCLUIDO || this == FALHOU;
    }
}
