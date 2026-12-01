package com.example.grupo_1_gameeducator.treinamento;

// AF (RF05): o que o worker avisa em ml.training.results, ja sem nada de JSON/AMQP.
public record ResultadoDeTreinamento(String id, StatusTreinamento status, String versaoModelo, Double acuracia, String erro) {
}
