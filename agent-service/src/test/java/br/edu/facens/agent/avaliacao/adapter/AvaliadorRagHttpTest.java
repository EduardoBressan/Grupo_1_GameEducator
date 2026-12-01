package br.edu.facens.agent.avaliacao.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.avaliacao.AvaliadorIndisponivelException;
import br.edu.facens.agent.avaliacao.ExecucaoRag;
import br.edu.facens.agent.avaliacao.ResultadoDaAvaliacao;
import br.edu.facens.agent.avaliacao.adapter.http.AvaliadorRagHttp;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

// RF06: adapter HTTP contra um servidor local que imita o avaliacao-service (FastAPI + RAGAS).
class AvaliadorRagHttpTest {

    private static final ExecucaoRag EXECUCAO = new ExecucaoRag("exec-1", "ana@empresa.com", 7L,
            "quero aprender devops",
            List.of("[trilha-devops.md / Containers] Docker e Compose."),
            "Comece pela trilha de DevOps.", "RAG_LLM", Instant.parse("2026-12-01T10:00:00Z"));

    private HttpServer servidor;

    @AfterEach
    void pararServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("Inicia a avaliacao no contrato da V5.3.2 e devolve o identificador")
    void iniciaEDevolveOId() throws IOException {
        AtomicReference<String> corpoRecebido = new AtomicReference<>();
        String baseUrl = subir(202, "{\"id\": \"a1b2\", \"status\": \"executando\"}", 0, corpoRecebido);

        String id = new AvaliadorRagHttp(baseUrl, 1000).iniciar(EXECUCAO, "referencia do professor");

        assertEquals("a1b2", id);
        String enviado = corpoRecebido.get();
        assertTrue(enviado.contains("\"trace_id\":\"exec-1\""), enviado);
        assertTrue(enviado.contains("\"question\":\"quero aprender devops\""), enviado);
        assertTrue(enviado.contains("\"answer\":\"Comece pela trilha de DevOps.\""), enviado);
        assertTrue(enviado.contains("\"contexts\":["), enviado);
        assertTrue(enviado.contains("\"reference\":\"referencia do professor\""), enviado);
    }

    @Test
    @DisplayName("Referencia nula vira string vazia no corpo (o servico decide quais metricas pedir)")
    void referenciaNulaViraVazia() throws IOException {
        AtomicReference<String> corpoRecebido = new AtomicReference<>();
        String baseUrl = subir(202, "{\"id\": \"a1\", \"status\": \"executando\"}", 0, corpoRecebido);

        new AvaliadorRagHttp(baseUrl, 1000).iniciar(EXECUCAO, null);

        assertTrue(corpoRecebido.get().contains("\"reference\":\"\""), corpoRecebido.get());
    }

    @Test
    @DisplayName("Le o resultado concluido com as quatro metricas")
    void leOResultadoCompleto() throws IOException {
        String json = """
                {"id": "a1", "execucao_id": "exec-1", "status": "concluida",
                 "metricas_pedidas": ["faithfulness", "answer_relevancy", "context_precision", "context_recall"],
                 "notas": {"faithfulness": 0.92, "answer_relevancy": 0.81, "context_precision": 1.0,
                           "context_recall": 0.5},
                 "referencia_informada": true, "motivo": null, "erro": null}
                """;
        String baseUrl = subir(200, json, 0, new AtomicReference<>());

        ResultadoDaAvaliacao resultado = new AvaliadorRagHttp(baseUrl, 1000).consultar("a1");

        assertEquals(ResultadoDaAvaliacao.Status.CONCLUIDA, resultado.status());
        assertEquals(4, resultado.metricasPedidas().size());
        assertEquals(0.92, resultado.notas().get("faithfulness"), 0.0001);
        assertTrue(resultado.referenciaInformada());
        assertNull(resultado.motivo());
    }

    @Test
    @DisplayName("Nota invalida ou nula nao vira zero: fica de fora das notas")
    void notaInvalidaNaoViraZero() throws IOException {
        String json = """
                {"id": "a1", "execucao_id": "exec-1", "status": "concluida",
                 "metricas_pedidas": ["faithfulness", "answer_relevancy"],
                 "notas": {"faithfulness": 0.7, "answer_relevancy": null, "context_precision": 1.7},
                 "referencia_informada": false}
                """;
        String baseUrl = subir(200, json, 0, new AtomicReference<>());

        ResultadoDaAvaliacao resultado = new AvaliadorRagHttp(baseUrl, 1000).consultar("a1");

        assertEquals(1, resultado.notas().size());
        assertTrue(resultado.notas().containsKey("faithfulness"));
        assertFalse(resultado.notas().containsKey("answer_relevancy"));
        assertFalse(resultado.notas().containsKey("context_precision"));
    }

    @Test
    @DisplayName("Falta de chave chega como motivo SEM_CHAVE, nao como erro generico")
    void falhaPorFaltaDeChave() throws IOException {
        String json = """
                {"id": "a1", "execucao_id": "exec-1", "status": "falhou",
                 "metricas_pedidas": ["faithfulness", "answer_relevancy"], "notas": {},
                 "referencia_informada": false, "motivo": "SEM_CHAVE",
                 "erro": "OPENAI_API_KEY nao configurada."}
                """;
        String baseUrl = subir(200, json, 0, new AtomicReference<>());

        ResultadoDaAvaliacao resultado = new AvaliadorRagHttp(baseUrl, 1000).consultar("a1");

        assertEquals(ResultadoDaAvaliacao.Status.FALHOU, resultado.status());
        assertTrue(resultado.faltaChave());
        assertTrue(resultado.notas().isEmpty());
    }

    @Test
    @DisplayName("Servico fora do ar vira AvaliadorIndisponivelException")
    void servicoForaDoAr() throws IOException {
        String baseUrl = subir(500, "erro interno", 0, new AtomicReference<>());
        AvaliadorRagHttp adapter = new AvaliadorRagHttp(baseUrl, 1000);

        assertThrows(AvaliadorIndisponivelException.class, () -> adapter.iniciar(EXECUCAO, ""));
        assertThrows(AvaliadorIndisponivelException.class, () -> adapter.consultar("a1"));
    }

    @Test
    @DisplayName("Resposta sem identificador tambem e tratada como indisponivel")
    void respostaSemIdentificador() throws IOException {
        String baseUrl = subir(202, "{\"status\": \"executando\"}", 0, new AtomicReference<>());

        assertThrows(AvaliadorIndisponivelException.class,
                () -> new AvaliadorRagHttp(baseUrl, 1000).iniciar(EXECUCAO, ""));
    }

    @Test
    @DisplayName("O timeout protege o agent-service de um avaliador lento")
    void respeitaOTimeout() throws IOException {
        String baseUrl = subir(200, "{\"id\": \"a1\"}", 900, new AtomicReference<>());

        assertThrows(AvaliadorIndisponivelException.class,
                () -> new AvaliadorRagHttp(baseUrl, 200).iniciar(EXECUCAO, ""));
    }

    private String subir(int status, String corpo, int atrasoMs, AtomicReference<String> corpoRecebido)
            throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(0), 0);
        servidor.createContext("/", troca -> {
            corpoRecebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (atrasoMs > 0) {
                try {
                    Thread.sleep(atrasoMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        });
        servidor.start();
        return "http://localhost:" + servidor.getAddress().getPort();
    }
}
