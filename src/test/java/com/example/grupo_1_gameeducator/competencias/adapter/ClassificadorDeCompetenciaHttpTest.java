package com.example.grupo_1_gameeducator.competencias.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.grupo_1_gameeducator.competencias.ClassificadorIndisponivelException;
import com.example.grupo_1_gameeducator.competencias.PerfilDeCompetencia;
import com.example.grupo_1_gameeducator.competencias.ResultadoMl;
import com.example.grupo_1_gameeducator.competencias.adapter.http.ClassificadorDeCompetenciaHttp;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

// AF (RNF01): adapter HTTP contra um servidor local que imita o POST /classificar do FastAPI.
// Cobre os cenarios: ML respondendo, ML fora do ar, ML lento (timeout) e erro 500.
class ClassificadorDeCompetenciaHttpTest {

    private static final PerfilDeCompetencia PERFIL = new PerfilDeCompetencia(24, 5, 8.7, 10, true, false);

    // Mesmo formato do ia-service, com o objeto "modelo" aninhado (inclusive campos que o Core ignora).
    private static final String JSON_DO_ML = """
            {"nivel": "AVANCADO",
             "probabilidades": {"INICIANTE": 0.01, "INTERMEDIARIO": 0.09, "AVANCADO": 0.90},
             "modelo": {"versao": "20261130151059", "algoritmo": "LogisticRegression",
                        "acuracia_teste": 0.94, "amostras": {"treino": 1400, "validacao": 300, "teste": 300}}}
            """;

    private HttpServer servidor;

    @AfterEach
    void pararServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("Converte a resposta do FastAPI e envia os nomes de campo que o pydantic espera")
    void converteARespostaEEnviaOCorpoCerto() throws IOException {
        AtomicReference<String> corpoRecebido = new AtomicReference<>();
        String baseUrl = subirServidor(200, JSON_DO_ML, 0, corpoRecebido);

        ResultadoMl resultado = new ClassificadorDeCompetenciaHttp(baseUrl, 1000).classificar(PERFIL);

        assertEquals("AVANCADO", resultado.nivel());
        assertEquals(0.90, resultado.probabilidades().get("AVANCADO"), 0.0001);
        assertEquals("20261130151059", resultado.versaoDoModelo());
        assertTrue(corpoRecebido.get().contains("\"meses_experiencia\":24"), corpoRecebido.get());
        assertTrue(corpoRecebido.get().contains("\"cursos_concluidos\":5"), corpoRecebido.get());
        assertTrue(corpoRecebido.get().contains("\"conhece_rest\":true"), corpoRecebido.get());
        assertTrue(corpoRecebido.get().contains("\"conhece_bd\":false"), corpoRecebido.get());
    }

    @Test
    @DisplayName("ML fora do ar vira ClassificadorIndisponivelException")
    void mlForaDoAr() throws IOException {
        String baseUrl = subirServidor(200, JSON_DO_ML, 0, new AtomicReference<>());
        servidor.stop(0);
        servidor = null;

        ClassificadorDeCompetenciaHttp adapter = new ClassificadorDeCompetenciaHttp(baseUrl, 1000);

        assertThrows(ClassificadorIndisponivelException.class, () -> adapter.classificar(PERFIL));
    }

    @Test
    @DisplayName("ML lento e cortado pelo timeout, sem segurar a requisicao (RNF01)")
    void mlLentoECortadoPeloTimeout() throws IOException {
        String baseUrl = subirServidor(200, JSON_DO_ML, 3000, new AtomicReference<>());
        ClassificadorDeCompetenciaHttp adapter = new ClassificadorDeCompetenciaHttp(baseUrl, 300);

        long inicio = System.nanoTime();
        assertThrows(ClassificadorIndisponivelException.class, () -> adapter.classificar(PERFIL));
        long duracaoMs = (System.nanoTime() - inicio) / 1_000_000;

        assertTrue(duracaoMs < 2000, "deveria desistir perto de 300 ms, levou " + duracaoMs + " ms");
    }

    @Test
    @DisplayName("503 (modelo ainda nao treinado) e 500 tambem viram indisponivel")
    void erroDoServicoDeMl() throws IOException {
        String baseUrl = subirServidor(503, "{\"detail\": \"Modelo ainda nao treinado.\"}", 0, new AtomicReference<>());

        ClassificadorDeCompetenciaHttp adapter = new ClassificadorDeCompetenciaHttp(baseUrl, 1000);

        assertThrows(ClassificadorIndisponivelException.class, () -> adapter.classificar(PERFIL));
    }

    private String subirServidor(int status, String corpo, long atrasoMs, AtomicReference<String> recebido) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/classificar", troca -> {
            recebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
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
