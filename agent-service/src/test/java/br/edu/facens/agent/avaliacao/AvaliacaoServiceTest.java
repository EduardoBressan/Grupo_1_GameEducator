package br.edu.facens.agent.avaliacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.avaliacao.adapter.http.RegistroDeExecucoesEmMemoria;
import br.edu.facens.agent.seguranca.Sessao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// RF06/RNF03: o caso de uso da avaliacao so com fakes das portas; nenhum HTTP, nenhum RAGAS, nenhum Spring.
class AvaliacaoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T10:00:00Z");
    private static final Sessao ANA = new Sessao("ana@empresa.com", "COLABORADOR", 7L, "tk-ana");
    private static final Sessao BRUNO = new Sessao("bruno@empresa.com", "COLABORADOR", 8L, "tk-bruno");
    private static final Sessao ADMIN = new Sessao("admin@empresa.com", "ADMIN", null, "tk-admin");

    private final List<String> referenciasEnviadas = new ArrayList<>();
    private RegistroDeExecucoesEmMemoria registro;
    private AvaliadorFake avaliador;
    private AvaliacaoService servico;

    @BeforeEach
    void preparar() {
        registro = new RegistroDeExecucoesEmMemoria(Clock.fixed(AGORA, ZoneOffset.UTC));
        avaliador = new AvaliadorFake();
        servico = new AvaliacaoService(registro, avaliador);
    }

    private ExecucaoRag execucaoDe(Sessao dono) {
        return registro.registrar(dono.email(), dono.alunoId(), "quero aprender devops",
                List.of("[trilha-devops.md / Containers] Docker e Compose."),
                "Comece pela trilha de DevOps.", "RAG_LLM");
    }

    @Test
    @DisplayName("Lista so as execucoes do proprio colaborador")
    void colaboradorVeSoAsSuas() {
        execucaoDe(ANA);
        execucaoDe(BRUNO);

        List<ExecucaoRag> minhas = servico.execucoes(ANA);

        assertEquals(1, minhas.size());
        assertEquals("ana@empresa.com", minhas.get(0).emailDoUsuario());
    }

    @Test
    @DisplayName("O ADMIN enxerga as execucoes de todos")
    void adminVeTodas() {
        execucaoDe(ANA);
        execucaoDe(BRUNO);

        assertEquals(2, servico.execucoes(ADMIN).size());
    }

    @Test
    @DisplayName("Avaliar devolve o identificador e manda pergunta, contextos e resposta ao avaliador")
    void avaliaEDevolveOIdentificador() {
        ExecucaoRag execucao = execucaoDe(ANA);

        String id = servico.avaliar(ANA, execucao.id(), "");

        assertEquals("aval-1", id);
        assertEquals(1, avaliador.recebidas.size());
        assertEquals("quero aprender devops", avaliador.recebidas.get(0).pergunta());
        assertEquals("Comece pela trilha de DevOps.", avaliador.recebidas.get(0).resposta());
        assertEquals(1, avaliador.recebidas.get(0).contextos().size());
    }

    @Test
    @DisplayName("RNF03: execucao de outro usuario responde 404, nao 403 (nao confirma que existe)")
    void naoDeixaAvaliarExecucaoDeOutro() {
        ExecucaoRag deBruno = execucaoDe(BRUNO);

        assertThrows(ExecucaoNaoEncontradaException.class, () -> servico.avaliar(ANA, deBruno.id(), ""));
        assertEquals(List.of(), avaliador.recebidas);
    }

    @Test
    @DisplayName("O ADMIN pode avaliar a execucao de qualquer um")
    void adminPodeAvaliarDeOutro() {
        ExecucaoRag deAna = execucaoDe(ANA);

        assertEquals("aval-1", servico.avaliar(ADMIN, deAna.id(), ""));
    }

    @Test
    @DisplayName("Execucao inexistente responde nao encontrada")
    void execucaoInexistente() {
        assertThrows(ExecucaoNaoEncontradaException.class, () -> servico.avaliar(ANA, "nao-existe", ""));
    }

    @Test
    @DisplayName("Execucao sem documento recuperado nao pode ser avaliada")
    void execucaoSemContextoNaoEAvaliavel() {
        ExecucaoRag vazia = registro.registrar(ANA.email(), 7L, "pergunta", List.of(), "resposta", "SEM_RESULTADOS");

        AvaliacaoInvalidaException erro = assertThrows(AvaliacaoInvalidaException.class,
                () -> servico.avaliar(ANA, vazia.id(), ""));
        assertTrue(erro.getMessage().contains("nao recuperou documentos"));
    }

    @Test
    @DisplayName("A referencia do professor chega limpa ao avaliador")
    void limpaAReferencia() {
        ExecucaoRag execucao = execucaoDe(ANA);

        servico.avaliar(ANA, execucao.id(), "  A trilha\n\n  comeca   por containers.  ");

        assertEquals("A trilha comeca por containers.", referenciasEnviadas.get(0));
    }

    @Test
    @DisplayName("Referencia acima do limite e recusada antes de gastar token")
    void referenciaGrandeDemais() {
        ExecucaoRag execucao = execucaoDe(ANA);
        String enorme = "a".repeat(AvaliacaoService.TAMANHO_MAXIMO_REFERENCIA + 1);

        assertThrows(AvaliacaoInvalidaException.class, () -> servico.avaliar(ANA, execucao.id(), enorme));
        assertEquals(List.of(), avaliador.recebidas);
    }

    @Test
    @DisplayName("Consultar o resultado exige ser dono da execucao avaliada")
    void consultaRespeitaODono() {
        ExecucaoRag deAna = execucaoDe(ANA);
        String id = servico.avaliar(ANA, deAna.id(), "");

        assertEquals(ResultadoDaAvaliacao.Status.CONCLUIDA, servico.consultar(ANA, id).status());
        assertThrows(ExecucaoNaoEncontradaException.class, () -> servico.consultar(BRUNO, id));
    }

    @Test
    @DisplayName("Consultar avaliacao desconhecida responde nao encontrada")
    void consultaAvaliacaoDesconhecida() {
        assertThrows(ExecucaoNaoEncontradaException.class, () -> servico.consultar(ANA, "aval-inexistente"));
    }

    @Test
    @DisplayName("Avaliador fora do ar vira AvaliadorIndisponivelException, sem mascarar")
    void avaliadorForaDoAr() {
        ExecucaoRag execucao = execucaoDe(ANA);
        avaliador.fora = true;

        assertThrows(AvaliadorIndisponivelException.class, () -> servico.avaliar(ANA, execucao.id(), ""));
    }

    @Test
    @DisplayName("Referencia nula e tratada como ausente")
    void referenciaNulaEhVazia() {
        assertEquals("", AvaliacaoService.limparReferencia(null));
    }

    @Test
    @DisplayName("Sem chave da OpenAI o resultado diz o motivo em vez de nota zero")
    void semChaveNaoViraZero() {
        ExecucaoRag execucao = execucaoDe(ANA);
        avaliador.semChave = true;
        String id = servico.avaliar(ANA, execucao.id(), "");

        ResultadoDaAvaliacao resultado = servico.consultar(ANA, id);

        assertEquals(ResultadoDaAvaliacao.Status.FALHOU, resultado.status());
        assertTrue(resultado.faltaChave());
        assertEquals(Map.of(), resultado.notas());
    }

    @Test
    @DisplayName("Status desconhecido do avaliador nao quebra a leitura")
    void statusDesconhecido() {
        assertEquals(ResultadoDaAvaliacao.Status.DESCONHECIDO, ResultadoDaAvaliacao.Status.de("outra-coisa"));
        assertEquals(ResultadoDaAvaliacao.Status.DESCONHECIDO, ResultadoDaAvaliacao.Status.de(null));
        assertEquals(ResultadoDaAvaliacao.Status.CONCLUIDA, ResultadoDaAvaliacao.Status.de("Concluida"));
    }

    @Test
    @DisplayName("A execucao nao e avaliavel sem resposta")
    void execucaoSemRespostaNaoEAvaliavel() {
        assertFalse(new ExecucaoRag("x", "a@b.com", 1L, "p", List.of("c"), "  ", "RAG_LLM", AGORA).avaliavel());
        assertFalse(new ExecucaoRag("x", "a@b.com", 1L, "p", List.of(), "r", "RAG_LLM", AGORA).avaliavel());
        assertTrue(new ExecucaoRag("x", "a@b.com", 1L, "p", List.of("c"), "r", "RAG_LLM", AGORA).avaliavel());
    }

    private class AvaliadorFake implements AvaliadorRagPort {

        private final List<ExecucaoRag> recebidas = new ArrayList<>();
        private boolean fora;
        private boolean semChave;

        @Override
        public String iniciar(ExecucaoRag execucao, String referencia) {
            if (fora) {
                throw new AvaliadorIndisponivelException("servico fora");
            }
            recebidas.add(execucao);
            referenciasEnviadas.add(referencia);
            return "aval-" + recebidas.size();
        }

        @Override
        public ResultadoDaAvaliacao consultar(String avaliacaoId) {
            if (semChave) {
                return new ResultadoDaAvaliacao(avaliacaoId, "exec", ResultadoDaAvaliacao.Status.FALHOU,
                        List.of("faithfulness", "answer_relevancy"), Map.of(), false, "SEM_CHAVE",
                        "OPENAI_API_KEY nao configurada.");
            }
            return new ResultadoDaAvaliacao(avaliacaoId, "exec", ResultadoDaAvaliacao.Status.CONCLUIDA,
                    List.of("faithfulness", "answer_relevancy"),
                    Map.of("faithfulness", 0.9, "answer_relevancy", 0.8), false, null, null);
        }
    }
}
