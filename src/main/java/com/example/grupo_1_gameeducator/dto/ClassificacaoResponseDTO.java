package com.example.grupo_1_gameeducator.dto;

import java.util.Map;

// Camada: DTO. Saida da classificacao (RF02). "origem" diz se veio do modelo ou se o ML estava indisponivel.
public class ClassificacaoResponseDTO {

    private Long alunoId;
    private String origem;
    private boolean classificado;
    private String nivel;
    private Map<String, Double> probabilidades;
    private String versaoDoModelo;
    private String mensagem;

    public ClassificacaoResponseDTO() {
    }

    public ClassificacaoResponseDTO(Long alunoId, String origem, boolean classificado, String nivel,
                                    Map<String, Double> probabilidades, String versaoDoModelo, String mensagem) {
        this.alunoId = alunoId;
        this.origem = origem;
        this.classificado = classificado;
        this.nivel = nivel;
        this.probabilidades = probabilidades;
        this.versaoDoModelo = versaoDoModelo;
        this.mensagem = mensagem;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public String getOrigem() {
        return origem;
    }

    public boolean isClassificado() {
        return classificado;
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

    public String getMensagem() {
        return mensagem;
    }
}
