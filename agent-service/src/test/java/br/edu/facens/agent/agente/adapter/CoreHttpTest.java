package br.edu.facens.agent.agente.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.agente.AcaoNoCoreFalhouException;
import br.edu.facens.agent.agente.ConsultasNoCorePort;
import br.edu.facens.agent.agente.adapter.http.CoreHttp;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// RF04/RNF03: o adapter do Core SEMPRE manda o token do usuario, e traduz 401/403 em mensagem clara.
class CoreHttpTest {

    private HttpServer servidor;
    private final Map<String, String> tokensRecebidos = new ConcurrentHashMap<>();
    private final Map<String, String> corposRecebidos = new ConcurrentHashMap<>();

    @AfterEach
    void parar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("Consulta de cursos e matriculas envia o token e converte a resposta")
    void consultasEnviamOToken() throws IOException {
        String baseUrl = subir(Map.of(
                "/api/cursos", new Resposta(200, "[{\"id\":2,\"titulo\":\"DevOps Essencial\",\"area\":\"Programacao\",\"descricao\":\"x\"}]"),
                "/api/matriculas/aluno/7", new Resposta(200, "[{\"id\":1,\"cursoTitulo\":\"Estruturas de Dados\",\"status\":\"CONCLUIDO\",\"mediaFinal\":9.0,\"alunoNome\":\"Ana\"}]")));
        CoreHttp core = new CoreHttp(baseUrl, 1000);

        List<ConsultasNoCorePort.CursoDoCatalogo> cursos = core.cursos("tk-ana");
        List<ConsultasNoCorePort.MatriculaDoAluno> matriculas = core.matriculas(7L, "tk-ana");

        assertEquals("DevOps Essencial", cursos.get(0).titulo());
        assertEquals(2L, cursos.get(0).id());
        assertEquals("CONCLUIDO", matriculas.get(0).status());
        assertEquals(9.0, matriculas.get(0).mediaFinal());
        assertEquals("Bearer tk-ana", tokensRecebidos.get("/api/cursos"));
        assertEquals("Bearer tk-ana", tokensRecebidos.get("/api/matriculas/aluno/7"));
    }

    @Test
    @DisplayName("Matricular envia alunoId e cursoId com o token e devolve o que aconteceu")
    void matricular() throws IOException {
        String baseUrl = subir(Map.of("/api/matriculas",
                new Resposta(200, "{\"id\":10,\"cursoTitulo\":\"DevOps Essencial\",\"status\":\"EM_ANDAMENTO\"}")));

        String resultado = new CoreHttp(baseUrl, 1000).matricular(7L, 2L, "tk-ana");

        assertTrue(resultado.contains("DevOps Essencial"), resultado);
        assertTrue(resultado.contains("10"), resultado);
        assertEquals("Bearer tk-ana", tokensRecebidos.get("/api/matriculas"));
        assertTrue(corposRecebidos.get("/api/matriculas").contains("\"alunoId\":7"));
        assertTrue(corposRecebidos.get("/api/matriculas").contains("\"cursoId\":2"));
    }

    @Test
    @DisplayName("Solicitar treinamento usa o endpoint do Core e devolve id e status")
    void treinamento() throws IOException {
        String baseUrl = subir(Map.of("/api/v1/treinamentos",
                new Resposta(202, "{\"id\":\"abc-123\",\"status\":\"PENDENTE\"}")));

        String resultado = new CoreHttp(baseUrl, 1000).solicitarTreinamento("tk-admin");

        assertTrue(resultado.contains("abc-123"), resultado);
        assertTrue(resultado.contains("PENDENTE"), resultado);
        assertEquals("Bearer tk-admin", tokensRecebidos.get("/api/v1/treinamentos"));
    }

    @Test
    @DisplayName("RNF03: 403 do Core (permissao reavaliada la) vira mensagem clara, nao stacktrace")
    void coreRecusa() throws IOException {
        String baseUrl = subir(Map.of("/api/matriculas", new Resposta(403, "{\"erro\":\"Acesso negado\"}")));
        CoreHttp core = new CoreHttp(baseUrl, 1000);

        AcaoNoCoreFalhouException erro = assertThrows(AcaoNoCoreFalhouException.class,
                () -> core.matricular(8L, 2L, "tk-ana"));

        assertTrue(erro.getMessage().contains("403"), erro.getMessage());
        assertTrue(erro.getMessage().contains("recusou"), erro.getMessage());
    }

    @Test
    @DisplayName("Core fora do ar vira AcaoNoCoreFalhouException")
    void coreForaDoAr() throws IOException {
        String baseUrl = subir(Map.of("/api/matriculas", new Resposta(200, "{}")));
        servidor.stop(0);
        servidor = null;
        CoreHttp core = new CoreHttp(baseUrl, 500);

        assertThrows(AcaoNoCoreFalhouException.class, () -> core.matricular(7L, 2L, "tk-ana"));
        assertThrows(AcaoNoCoreFalhouException.class, () -> core.solicitarTreinamento("tk-admin"));
    }

    private record Resposta(int status, String corpo) {
    }

    private String subir(Map<String, Resposta> rotas) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        rotas.forEach((caminho, r) -> servidor.createContext(caminho, troca -> {
            String token = troca.getRequestHeaders().getFirst("Authorization");
            tokensRecebidos.put(caminho, token == null ? "(sem token)" : token);
            corposRecebidos.put(caminho, new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = r.corpo().getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(r.status(), bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        }));
        servidor.start();
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }
}
