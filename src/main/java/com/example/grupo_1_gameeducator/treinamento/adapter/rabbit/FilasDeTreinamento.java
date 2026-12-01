package com.example.grupo_1_gameeducator.treinamento.adapter.rabbit;

// AF (RNF02): nomes da topologia. O ml-worker (Python) declara as MESMAS filas com os MESMOS argumentos.
public final class FilasDeTreinamento {

    public static final String PEDIDOS = "ml.training.requests";
    public static final String DLQ = "ml.training.requests.dlq";
    public static final String RESULTADOS = "ml.training.results";

    private FilasDeTreinamento() {
    }
}
