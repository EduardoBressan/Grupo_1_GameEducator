package com.example.grupo_1_gameeducator.competencias;

import java.util.Map;

// AF (RF02): o que a porta de saida devolve; nao carrega nada de HTTP nem de JSON.
public record ResultadoMl(String nivel, Map<String, Double> probabilidades, String versaoDoModelo) {
}
