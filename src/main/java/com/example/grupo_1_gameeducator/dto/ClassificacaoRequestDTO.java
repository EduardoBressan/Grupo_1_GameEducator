package com.example.grupo_1_gameeducator.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// Camada: DTO. Dados que o colaborador informa para a classificacao (RF02). Todos opcionais.
public class ClassificacaoRequestDTO {

    @Min(0)
    @Max(600)
    private Integer mesesExperiencia;

    @Min(0)
    @Max(100)
    private Integer horasEstudoSemana;

    private Boolean conheceRest;
    private Boolean conheceBd;

    public Integer getMesesExperiencia() {
        return mesesExperiencia;
    }

    public void setMesesExperiencia(Integer mesesExperiencia) {
        this.mesesExperiencia = mesesExperiencia;
    }

    public Integer getHorasEstudoSemana() {
        return horasEstudoSemana;
    }

    public void setHorasEstudoSemana(Integer horasEstudoSemana) {
        this.horasEstudoSemana = horasEstudoSemana;
    }

    public Boolean getConheceRest() {
        return conheceRest;
    }

    public void setConheceRest(Boolean conheceRest) {
        this.conheceRest = conheceRest;
    }

    public Boolean getConheceBd() {
        return conheceBd;
    }

    public void setConheceBd(Boolean conheceBd) {
        this.conheceBd = conheceBd;
    }
}
