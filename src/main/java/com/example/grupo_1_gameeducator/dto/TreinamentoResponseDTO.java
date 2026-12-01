package com.example.grupo_1_gameeducator.dto;

import java.time.Instant;

// Camada: DTO. Andamento de um pedido de treinamento.
public class TreinamentoResponseDTO {

    private String id;
    private String status;
    private String solicitadoPor;
    private Instant criadaEm;
    private Instant atualizadaEm;
    private boolean enviadaAoBroker;
    private String versaoModelo;
    private Double acuracia;
    private String erro;
    private String mensagem;

    public TreinamentoResponseDTO() {
    }

    public TreinamentoResponseDTO(String id, String status, String solicitadoPor, Instant criadaEm,
                                  Instant atualizadaEm, boolean enviadaAoBroker, String versaoModelo,
                                  Double acuracia, String erro, String mensagem) {
        this.id = id;
        this.status = status;
        this.solicitadoPor = solicitadoPor;
        this.criadaEm = criadaEm;
        this.atualizadaEm = atualizadaEm;
        this.enviadaAoBroker = enviadaAoBroker;
        this.versaoModelo = versaoModelo;
        this.acuracia = acuracia;
        this.erro = erro;
        this.mensagem = mensagem;
    }

    public String getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public String getSolicitadoPor() {
        return solicitadoPor;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public Instant getAtualizadaEm() {
        return atualizadaEm;
    }

    public boolean isEnviadaAoBroker() {
        return enviadaAoBroker;
    }

    public String getVersaoModelo() {
        return versaoModelo;
    }

    public Double getAcuracia() {
        return acuracia;
    }

    public String getErro() {
        return erro;
    }

    public String getMensagem() {
        return mensagem;
    }
}
