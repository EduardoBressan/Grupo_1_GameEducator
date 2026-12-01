package br.edu.facens.agent.avaliacao.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.avaliacao.ExecucaoRag;
import br.edu.facens.agent.avaliacao.adapter.http.RegistroDeExecucoesEmMemoria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

// RF06: registro em memoria das execucoes do RAG.
class RegistroDeExecucoesEmMemoriaTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T10:00:00Z");

    private RegistroDeExecucoesEmMemoria registro(Instant instante) {
        return new RegistroDeExecucoesEmMemoria(Clock.fixed(instante, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Registrar devolve a execucao com id proprio e o momento do relogio")
    void registraComIdEData() {
        ExecucaoRag execucao = registro(AGORA)
                .registrar("ana@empresa.com", 7L, "p", List.of("c"), "r", "RAG_LLM");

        assertFalse(execucao.id().isBlank());
        assertEquals(AGORA, execucao.criadaEm());
        assertEquals("ana@empresa.com", execucao.emailDoUsuario());
    }

    @Test
    @DisplayName("Cada usuario so recupera as proprias execucoes")
    void separaPorUsuario() {
        RegistroDeExecucoesEmMemoria registro = registro(AGORA);
        registro.registrar("ana@empresa.com", 7L, "p", List.of("c"), "r", "RAG_LLM");
        registro.registrar("bruno@empresa.com", 8L, "p", List.of("c"), "r", "RAG_LLM");

        assertEquals(1, registro.doUsuario("ana@empresa.com").size());
        assertEquals(2, registro.todas().size());
        assertEquals(0, registro.doUsuario("carla@empresa.com").size());
    }

    @Test
    @DisplayName("A listagem vem da mais recente para a mais antiga")
    void ordenaDaMaisRecente() {
        RelogioQueAnda relogio = new RelogioQueAnda(AGORA);
        RegistroDeExecucoesEmMemoria registro = new RegistroDeExecucoesEmMemoria(relogio);

        ExecucaoRag antiga = registro.registrar("ana@empresa.com", 7L, "antiga", List.of("c"), "r", "RAG_LLM");
        relogio.avancar(60);
        ExecucaoRag recente = registro.registrar("ana@empresa.com", 7L, "recente", List.of("c"), "r", "RAG_LLM");

        assertEquals(List.of(recente.id(), antiga.id()),
                registro.doUsuario("ana@empresa.com").stream().map(ExecucaoRag::id).toList());
        assertEquals(recente.id(), registro.todas().get(0).id());
    }

    @Test
    @DisplayName("O vinculo avaliacao -> execucao respeita quem e o dono")
    void vinculaAvaliacaoAExecucao() {
        RegistroDeExecucoesEmMemoria registro = registro(AGORA);
        ExecucaoRag execucao = registro.registrar("ana@empresa.com", 7L, "p", List.of("c"), "r", "RAG_LLM");

        registro.vincularAvaliacao("aval-1", execucao.id());

        assertEquals(execucao.id(), registro.execucaoDaAvaliacao("aval-1").orElseThrow().id());
        assertTrue(registro.execucaoDaAvaliacao("aval-desconhecida").isEmpty());
        assertTrue(registro.execucaoDaAvaliacao(null).isEmpty());
    }

    @Test
    @DisplayName("Identificador nulo ou desconhecido nao quebra a busca")
    void buscaTolerante() {
        RegistroDeExecucoesEmMemoria registro = registro(AGORA);

        assertTrue(registro.buscar(null).isEmpty());
        assertTrue(registro.buscar("nao-existe").isEmpty());
    }

    @Test
    @DisplayName("O historico nao cresce sem limite: as mais antigas sao descartadas")
    void descartaAsMaisAntigas() {
        RegistroDeExecucoesEmMemoria registro = registro(AGORA);
        for (int i = 0; i < RegistroDeExecucoesEmMemoria.LIMITE + 10; i++) {
            registro.registrar("ana@empresa.com", 7L, "p" + i, List.of("c"), "r", "RAG_LLM");
        }

        assertTrue(registro.todas().size() <= RegistroDeExecucoesEmMemoria.LIMITE);
    }

    @Test
    @DisplayName("Os contextos guardados sao imutaveis (ninguem altera a evidencia depois)")
    void contextosImutaveis() {
        ExecucaoRag execucao = registro(AGORA)
                .registrar("ana@empresa.com", 7L, "p", new java.util.ArrayList<>(List.of("c")), "r", "RAG_LLM");

        assertThrows(UnsupportedOperationException.class, () -> execucao.contextos().add("injetado"));
        assertEquals(1, execucao.contextos().size());
    }

    // Relogio de teste que avanca sob comando, para conferir a ordenacao por data.
    private static class RelogioQueAnda extends Clock {

        private Instant agora;

        RelogioQueAnda(Instant inicio) {
            this.agora = inicio;
        }

        void avancar(long segundos) {
            agora = agora.plusSeconds(segundos);
        }

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
