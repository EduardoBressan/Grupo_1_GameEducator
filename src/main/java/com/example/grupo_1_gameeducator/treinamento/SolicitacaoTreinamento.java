package com.example.grupo_1_gameeducator.treinamento;

import java.time.Instant;
import java.util.UUID;

// AF (RF05): pedido de treinamento do modelo de ML e a trilha do seu andamento.
// Classe de dominio pura: quem a grava no banco e o adapter JPA.
public class SolicitacaoTreinamento {

    private final String id;
    private final String solicitadoPor;
    private final int semente;
    private final boolean simularFalha;
    private final Instant criadaEm;

    private boolean publicada;
    private StatusTreinamento status;
    private Instant atualizadaEm;
    private String versaoModelo;
    private Double acuracia;
    private String erro;

    public SolicitacaoTreinamento(String id, String solicitadoPor, int semente, boolean simularFalha,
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

    public static SolicitacaoTreinamento nova(String solicitadoPor, int semente, boolean simularFalha, Instant agora) {
        return new SolicitacaoTreinamento(UUID.randomUUID().toString(), solicitadoPor, semente, simularFalha,
                agora, false, StatusTreinamento.PENDENTE, agora, null, null, null);
    }

    // O broker aceitou a mensagem: a partir daqui ela esta na fila duravel e nao deve ser publicada de novo.
    public void marcarPublicada() {
        this.publicada = true;
    }

    // Aplica o que o worker avisou. Um estado final nunca e sobrescrito, e nunca se volta de EM_EXECUCAO para PENDENTE:
    // o RabbitMQ pode entregar a mesma mensagem mais de uma vez (at-least-once), entao isto e idempotente.
    public boolean aplicar(ResultadoDeTreinamento resultado, Instant agora) {
        if (status.terminal() || resultado.status() == StatusTreinamento.PENDENTE) {
            return false;
        }
        this.status = resultado.status();
        this.atualizadaEm = agora;
        if (resultado.status() == StatusTreinamento.CONCLUIDO) {
            this.versaoModelo = resultado.versaoModelo();
            this.acuracia = resultado.acuracia();
            this.erro = null;
        } else if (resultado.status() == StatusTreinamento.FALHOU) {
            this.erro = resultado.erro();
        }
        return true;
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

    public boolean isPublicada() {
        return publicada;
    }

    public Instant getCriadaEm() {
        return criadaEm;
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
