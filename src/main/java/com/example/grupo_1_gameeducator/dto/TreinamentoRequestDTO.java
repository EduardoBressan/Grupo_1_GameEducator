package com.example.grupo_1_gameeducator.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// Camada: DTO. Corpo opcional de POST /api/v1/treinamentos.
public class TreinamentoRequestDTO {

    @Min(0)
    @Max(100000)
    private Integer semente;

    // So para demonstracao (retentativas e DLQ); o worker ignora a menos que WORKER_PERMITE_SIMULACAO=true.
    private boolean simularFalha;

    public Integer getSemente() {
        return semente;
    }

    public void setSemente(Integer semente) {
        this.semente = semente;
    }

    public boolean isSimularFalha() {
        return simularFalha;
    }

    public void setSimularFalha(boolean simularFalha) {
        this.simularFalha = simularFalha;
    }
}
