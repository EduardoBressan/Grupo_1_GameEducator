package br.edu.facens.agent.agente.adapter.http;

import br.edu.facens.agent.agente.AcaoNoCoreFalhouException;
import br.edu.facens.agent.agente.AcoesNoCorePort;
import br.edu.facens.agent.agente.ConsultasNoCorePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

// RF04/RNF03: unico ponto que fala com o Core. TODA chamada leva o token do usuario:
// quem autoriza de fato e o Core, com a identidade de quem pediu, nunca a do agente.
@Component
public class CoreHttp implements ConsultasNoCorePort, AcoesNoCorePort {

    private final RestClient http;

    public CoreHttp(@Value("${core.base-url:http://localhost:8081}") String baseUrl,
                    @Value("${core.timeout-ms:3000}") long timeoutMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofMillis(timeoutMs));
        fabrica.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(fabrica).build();
    }

    @Override
    public List<CursoDoCatalogo> cursos(String token) {
        Curso[] cursos = http.get().uri("/api/cursos").header("Authorization", bearer(token))
                .retrieve().body(Curso[].class);
        return cursos == null ? List.of()
                : Arrays.stream(cursos).map(c -> new CursoDoCatalogo(c.id, c.titulo, c.area)).toList();
    }

    @Override
    public List<MatriculaDoAluno> matriculas(Long alunoId, String token) {
        Matricula[] matriculas = http.get().uri("/api/matriculas/aluno/{id}", alunoId)
                .header("Authorization", bearer(token)).retrieve().body(Matricula[].class);
        return matriculas == null ? List.of()
                : Arrays.stream(matriculas)
                .map(m -> new MatriculaDoAluno(m.id, m.cursoTitulo, m.status, m.mediaFinal)).toList();
    }

    @Override
    public String matricular(Long alunoId, Long cursoId, String token) {
        try {
            Matricula criada = http.post().uri("/api/matriculas")
                    .header("Authorization", bearer(token))
                    .header("Content-Type", "application/json")
                    .body(Map.of("alunoId", alunoId, "cursoId", cursoId))
                    .retrieve().body(Matricula.class);
            if (criada == null) {
                throw new AcaoNoCoreFalhouException("O Core nao devolveu a matricula criada.");
            }
            return "Matricula criada em " + criada.cursoTitulo + " (numero " + criada.id + ").";
        } catch (RestClientResponseException e) {
            throw new AcaoNoCoreFalhouException(mensagemDoCore(e), e);
        } catch (RuntimeException e) {
            throw new AcaoNoCoreFalhouException("O Core nao respondeu: " + e.getMessage(), e);
        }
    }

    @Override
    public String solicitarTreinamento(String token) {
        try {
            Treinamento criado = http.post().uri("/api/v1/treinamentos")
                    .header("Authorization", bearer(token))
                    .header("Content-Type", "application/json")
                    .body(Map.of())
                    .retrieve().body(Treinamento.class);
            if (criado == null) {
                throw new AcaoNoCoreFalhouException("O Core nao devolveu o pedido de treinamento.");
            }
            return "Treinamento solicitado (pedido " + criado.id + ", status " + criado.status + ").";
        } catch (RestClientResponseException e) {
            throw new AcaoNoCoreFalhouException(mensagemDoCore(e), e);
        } catch (RuntimeException e) {
            throw new AcaoNoCoreFalhouException("O Core nao respondeu: " + e.getMessage(), e);
        }
    }

    private static String bearer(String token) {
        return "Bearer " + (token != null ? token : "");
    }

    // 401/403 do Core sao a prova de que a permissao e reavaliada la; a mensagem vai para o usuario.
    private static String mensagemDoCore(RestClientResponseException e) {
        int codigo = e.getStatusCode().value();
        if (codigo == 401 || codigo == 403) {
            return "O Core recusou a acao para o seu usuario (HTTP " + codigo + ").";
        }
        return "O Core recusou a acao (HTTP " + codigo + ").";
    }

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public static class Curso {
        public Long id;
        public String titulo;
        public String area;
    }

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public static class Matricula {
        public Long id;
        public String cursoTitulo;
        public String status;
        public Double mediaFinal;
    }

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public static class Treinamento {
        public String id;
        public String status;
    }
}
