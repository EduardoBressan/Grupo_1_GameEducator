package com.example.grupo_1_gameeducator.treinamento.adapter.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import com.example.grupo_1_gameeducator.treinamento.StatusTreinamento;

import java.time.Instant;

@Entity
@Table(name = "solicitacoes_treinamento")
public class SolicitacaoTreinamentoEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false)
    private String solicitadoPor;

    @Column(nullable = false)
    private int semente;

    @Column(nullable = false)
    private boolean simularFalha;

    @Column(nullable = false)
    private Instant criadaEm;

    @Column(nullable = false)
    private boolean publicada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusTreinamento status;

    @Column(nullable = false)
    private Instant atualizadaEm;

    private String versaoModelo;
    private Double acuracia;

    @Column(length = 400)
    private String erro;

    // So o JPA usa.
    protected SolicitacaoTreinamentoEntity() {
    }

    public SolicitacaoTreinamentoEntity(String id, String solicitadoPor, int semente, boolean simularFalha,
                                        Instant criadaEm, boolean publicada, StatusTreinamento status,
                                        Instant atualizadaEm, String versaoModelo, Double acuracia, String erro) {
        this.id = id;
        this.solicitadoPor = solicitadoPor;
        this.semente = semente;
        this.simularFalha = simularFalha;
        this.criadaEm = criadaEm;
        this.publicada = publicada;
        this.status = status;
        this.atualizadaEm = atualizadaEm;
        this.versaoModelo = versaoModelo;
        this.acuracia = acuracia;
        this.erro = erro;
    }

    public String getId() {
        return id;
    }

    public String getSolicitadoPor() {
        return solicitadoPor;
    }

    public int getSemente() {
        return semente;
    }

    public boolean isSimularFalha() {
        return simularFalha;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public boolean isPublicada() {
        return publicada;
    }

    public StatusTreinamento getStatus() {
        return status;
    }

    public Instant getAtualizadaEm() {
        return atualizadaEm;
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
}
