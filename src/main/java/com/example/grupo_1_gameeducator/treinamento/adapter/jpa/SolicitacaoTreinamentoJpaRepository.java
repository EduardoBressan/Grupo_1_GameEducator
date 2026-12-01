package com.example.grupo_1_gameeducator.treinamento.adapter.jpa;

import com.example.grupo_1_gameeducator.treinamento.StatusTreinamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

interface SolicitacaoTreinamentoJpaRepository extends JpaRepository<SolicitacaoTreinamentoEntity, String> {

    List<SolicitacaoTreinamentoEntity> findAllByOrderByCriadaEmDesc();

    List<SolicitacaoTreinamentoEntity> findByPublicadaFalseAndStatusAndCriadaEmBeforeOrderByCriadaEmAsc(
            StatusTreinamento status, Instant limite);

    @Modifying
    @Query("update SolicitacaoTreinamentoEntity s set s.publicada = true where s.id = :id")
    int marcarPublicada(@Param("id") String id);
}
