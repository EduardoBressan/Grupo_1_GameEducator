package br.edu.facens.agent.recomendacao.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.recomendacao.BuscaIndisponivelException;
import br.edu.facens.agent.recomendacao.Trecho;
import br.edu.facens.agent.recomendacao.adapter.http.DocumentSearchHttp;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

// RF03/RNF04: adapter HTTP contra um servidor local que imita GET /rag/search do ia-service.
class DocumentSearchHttpTest {

    private static final String JSON_DA_BUSCA = """
            {"consulta": "devops", "resultados": [
              {"documento": "trilha-devops.md", "titulo": "Trilha de DevOps", "secao": "Curso DevOps Essencial",
               "trecho": "O curso cobre CI/CD e conteineres.", "score": 0.4212},
              {"documento": "politica-capacitacao.md", "titulo": "Politica de Capacitacao", "secao": "Horas de estudo",
               "trecho": "Quatro horas semanais.", "score": 0.1131}
            ]}
            """;

    private HttpServer servidor;

    @AfterEach
    void pararServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("Converte a resposta do FastAPI em trechos com fonte e score")
    void converteOsTrechos() throws IOException {
        AtomicReference<String> consultaRecebida = new AtomicReference<>();
        String baseUrl = subirServidor(200, JSON_DA_BUSCA, 0, consultaRecebida);

        List<Trecho> trechos = new DocumentSearchHttp(baseUrl, 1000).buscar("quero devops", 2);

        assertEquals(2, trechos.size());
        assertEquals("trilha-devops.md", trechos.get(0).documento());
        assertEquals("Curso DevOps Essencial", trechos.get(0).secao());
        assertEquals(0.4212, trechos.get(0).score(), 0.0001);
        assertTrue(consultaRecebida.get().contains("k=2"), consultaRecebida.get());
    }

    @Test
    @DisplayName("A consulta do usuario e codificada na URL (acentos, espacos e & nao quebram a chamada)")
    void codificaAConsulta() throws IOException {
        AtomicReference<String> consultaRecebida = new AtomicReference<>();
        String baseUrl = subirServidor(200, JSON_DA_BUSCA, 0, consultaRecebida);

        new DocumentSearchHttp(baseUrl, 1000).buscar("integração contínua & pipelines", 4);

        String query = consultaRecebida.get();
        assertTrue(query.contains("k=4"), query);
        assertEquals(2, query.split("&").length, query); // so q e k: o & do texto foi codificado
    }

    @Test
    @DisplayName("Servico de busca fora do ar vira BuscaIndisponivelException")
    void buscaForaDoAr() throws IOException {
        String baseUrl = subirServidor(200, JSON_DA_BUSCA, 0, new AtomicReference<>());
        servidor.stop(0);
        servidor = null;

        DocumentSearchHttp adapter = new DocumentSearchHttp(baseUrl, 1000);

        assertThrows(BuscaIndisponivelException.class, () -> adapter.buscar("devops", 4));
    }

    @Test
    @DisplayName("Servico lento e cortado pelo timeout")
    void buscaLenta() throws IOException {
        String baseUrl = subirServidor(200, JSON_DA_BUSCA, 3000, new AtomicReference<>());
        DocumentSearchHttp adapter = new DocumentSearchHttp(baseUrl, 300);

        long inicio = System.nanoTime();
        assertThrows(BuscaIndisponivelException.class, () -> adapter.buscar("devops", 4));

        assertTrue((System.nanoTime() - inicio) / 1_000_000 < 2000);
    }

    @Test
    @DisplayName("Erro 500 e resposta sem o campo resultados tambem viram indisponivel")
    void respostasRuins() throws IOException {
        String baseUrl = subirServidor(500, "{\"detail\": \"erro\"}", 0, new AtomicReference<>());
        assertThrows(BuscaIndisponivelException.class, () -> new DocumentSearchHttp(baseUrl, 1000).buscar("x", 4));
        servidor.stop(0);

        String outro = subirServidor(200, "{\"consulta\": \"x\"}", 0, new AtomicReference<>());
        assertThrows(BuscaIndisponivelException.class, () -> new DocumentSearchHttp(outro, 1000).buscar("x", 4));
    }

    @Test
    @DisplayName("Lista vazia NAO e erro: significa que nada relevante foi encontrado")
    void listaVaziaNaoEErro() throws IOException {
        String baseUrl = subirServidor(200, "{\"consulta\": \"x\", \"resultados\": []}", 0, new AtomicReference<>());

        assertEquals(List.of(), new DocumentSearchHttp(baseUrl, 1000).buscar("bolo de chocolate", 4));
    }

    private String subirServidor(int status, String corpo, long atrasoMs, AtomicReference<String> consulta) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/rag/search", troca -> {
            consulta.set(troca.getRequestURI().getRawQuery());
            try {
                Thread.sleep(atrasoMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            } catch (IOException e) {
                // o cliente pode ter desistido pelo timeout
            }
        });
        servidor.start();
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }
}
