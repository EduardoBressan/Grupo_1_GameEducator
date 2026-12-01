package com.example.grupo_1_gameeducator.treinamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

// AF (RF05): regras de estado do pedido. At-least-once do RabbitMQ exige que aplicar() seja idempotente.
class SolicitacaoTreinamentoTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant T1 = T0.plusSeconds(5);

    private static SolicitacaoTreinamento nova() {
        return SolicitacaoTreinamento.nova("admin@empresa.com", 42, false, T0);
    }

    @Test
    @DisplayName("Nasce PENDENTE e nao publicada")
    void nasceComoPendente() {
        SolicitacaoTreinamento s = nova();

        assertEquals(StatusTreinamento.PENDENTE, s.getStatus());
        assertFalse(s.isPublicada());
        assertEquals(T0, s.getAtualizadaEm());
    }

    @Test
    @DisplayName("PENDENTE -> EM_EXECUCAO -> CONCLUIDO guarda versao e acuracia")
    void caminhoFeliz() {
        SolicitacaoTreinamento s = nova();

        assertTrue(s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.EM_EXECUCAO, null, null, null), T1));
        assertTrue(s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.CONCLUIDO, "v7", 0.94, null), T1.plusSeconds(3)));

        assertEquals(StatusTreinamento.CONCLUIDO, s.getStatus());
        assertEquals("v7", s.getVersaoModelo());
        assertEquals(0.94, s.getAcuracia());
        assertEquals(T1.plusSeconds(3), s.getAtualizadaEm());
    }

    @Test
    @DisplayName("Estado final nao e sobrescrito por mensagem repetida ou atrasada")
    void estadoFinalEImutavel() {
        SolicitacaoTreinamento s = nova();
        s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.CONCLUIDO, "v7", 0.94, null), T1);

        assertFalse(s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.EM_EXECUCAO, null, null, null), T1.plusSeconds(1)));
        assertFalse(s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.FALHOU, null, null, "x"), T1.plusSeconds(2)));

        assertEquals(StatusTreinamento.CONCLUIDO, s.getStatus());
        assertEquals("v7", s.getVersaoModelo());
        assertNull(s.getErro());
    }

    @Test
    @DisplayName("FALHOU guarda o motivo; mensagem PENDENTE do worker e ignorada")
    void falhaEPendenteIgnorado() {
        SolicitacaoTreinamento s = nova();

        assertFalse(s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.PENDENTE, null, null, null), T1));
        assertTrue(s.aplicar(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.FALHOU, null, null, "boom"), T1));

        assertEquals(StatusTreinamento.FALHOU, s.getStatus());
        assertEquals("boom", s.getErro());
    }
}
