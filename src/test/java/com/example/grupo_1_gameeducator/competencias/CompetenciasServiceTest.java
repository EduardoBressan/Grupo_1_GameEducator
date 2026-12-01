package com.example.grupo_1_gameeducator.competencias;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

// AF (RF02/RNF01): o caso de uso e testado so com fakes das portas, sem Spring, banco nem HTTP.
class CompetenciasServiceTest {

    private static final PerfilDeCompetencia HISTORICO = new PerfilDeCompetencia(0, 5, 8.7, 0, false, false);

    @Test
    @DisplayName("Combina o historico das matriculas com o que o colaborador informou e devolve o nivel do modelo")
    void classificaComPerfilCompleto() {
        AtomicReference<PerfilDeCompetencia> recebido = new AtomicReference<>();
        CompetenciasApi api = new CompetenciasService(
                id -> Optional.of(HISTORICO),
                perfil -> {
                    recebido.set(perfil);
                    return new ResultadoMl("AVANCADO", Map.of("AVANCADO", 0.9, "INTERMEDIARIO", 0.1), "v1");
                });

        Classificacao resultado = api.classificar(1L, 36, 10, true, false);

        assertEquals("AVANCADO", resultado.getNivel());
        assertEquals(Classificacao.Origem.ML, resultado.getOrigem());
        assertEquals("v1", resultado.getVersaoDoModelo());
        assertEquals(new PerfilDeCompetencia(36, 5, 8.7, 10, true, false), recebido.get());
    }

    @Test
    @DisplayName("Dados nao informados assumem o padrao (0 / falso)")
    void padroesQuandoNaoInformado() {
        AtomicReference<PerfilDeCompetencia> recebido = new AtomicReference<>();
        CompetenciasApi api = new CompetenciasService(
                id -> Optional.of(HISTORICO),
                perfil -> {
                    recebido.set(perfil);
                    return new ResultadoMl("INICIANTE", Map.of(), "v1");
                });

        api.classificar(1L, null, null, null, null);

        assertEquals(new PerfilDeCompetencia(0, 5, 8.7, 0, false, false), recebido.get());
    }

    @Test
    @DisplayName("ML fora do ar nao vira erro: volta INDISPONIVEL e sem nivel")
    void mlForaDoArDegradaSemErro() {
        CompetenciasApi api = new CompetenciasService(
                id -> Optional.of(HISTORICO),
                perfil -> {
                    throw new ClassificadorIndisponivelException("timeout");
                });

        Classificacao resultado = api.classificar(1L, null, null, null, null);

        assertEquals(Classificacao.Origem.INDISPONIVEL, resultado.getOrigem());
        assertFalse(resultado.isClassificado());
        assertNull(resultado.getNivel());
        assertTrue(resultado.getProbabilidades().isEmpty());
    }

    @Test
    @DisplayName("Colaborador inexistente e erro de negocio, nao e indisponibilidade do ML")
    void colaboradorInexistente() {
        CompetenciasApi api = new CompetenciasService(
                id -> Optional.empty(),
                perfil -> {
                    throw new AssertionError("nao deveria chamar o ML");
                });

        assertThrows(ColaboradorNaoEncontradoException.class,
                () -> api.classificar(99L, null, null, null, null));
    }
}
