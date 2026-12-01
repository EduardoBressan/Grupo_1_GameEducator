package com.example.grupo_1_gameeducator.competencias;

import java.util.Map;

// AF (RF02/RNF01): resultado da classificacao, dizendo de onde veio (mesmo padrao de Recomendacoes).
public class Classificacao {

    public enum Origem {
        ML,
        INDISPONIVEL
    }

    private final Long alunoId;
    private final Origem origem;
    private final String nivel;
    private final Map<String, Double> probabilidades;
    private final String versaoDoModelo;

    private Classificacao(Long alunoId, Origem origem, String nivel,
                          Map<String, Double> probabilidades, String versaoDoModelo) {
        this.alunoId = alunoId;
        this.origem = origem;
        this.nivel = nivel;
        this.probabilidades = probabilidades;
        this.versaoDoModelo = versaoDoModelo;
    }

    public static Classificacao doModelo(Long alunoId, ResultadoMl resultado) {
        return new Classificacao(alunoId, Origem.ML, resultado.nivel(),
                Map.copyOf(resultado.probabilidades()), resultado.versaoDoModelo());
    }

    // Comportamento degradado: sem nivel, mas sem erro para quem chamou.
    public static Classificacao indisponivel(Long alunoId) {
        return new Classificacao(alunoId, Origem.INDISPONIVEL, null, Map.of(), null);
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public Origem getOrigem() {
        return origem;
    }

    public String getNivel() {
        return nivel;
    }

    public Map<String, Double> getProbabilidades() {
        return probabilidades;
    }

    public String getVersaoDoModelo() {
        return versaoDoModelo;
    }

    public boolean isClassificado() {
        return origem == Origem.ML;
    }
}
