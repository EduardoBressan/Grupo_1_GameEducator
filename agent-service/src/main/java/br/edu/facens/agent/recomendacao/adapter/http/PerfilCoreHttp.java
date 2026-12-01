package br.edu.facens.agent.recomendacao.adapter.http;

import br.edu.facens.agent.recomendacao.PerfilDoColaborador;
import br.edu.facens.agent.recomendacao.PerfilPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

// RF03/RNF03: busca o historico no Core COM O TOKEN DO PROPRIO USUARIO. O Core aplica a regra de dono:
// mesmo que este servico tivesse um bug, um colaborador nao leria o historico de outro.
@Component
public class PerfilCoreHttp implements PerfilPort {

    private static final Logger LOG = LoggerFactory.getLogger(PerfilCoreHttp.class);

    private final RestClient http;

    public PerfilCoreHttp(@Value("${core.base-url:http://localhost:8081}") String baseUrl,
                          @Value("${core.timeout-ms:3000}") long timeoutMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofMillis(timeoutMs));
        fabrica.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(fabrica).build();
    }

    @Override
    public Optional<PerfilDoColaborador> perfilDe(Long alunoId, String tokenDoUsuario) {
        try {
            Matricula[] matriculas = http.get()
                    .uri("/api/matriculas/aluno/{id}", alunoId)
                    .header("Authorization", "Bearer " + (tokenDoUsuario != null ? tokenDoUsuario : ""))
                    .retrieve()
                    .body(Matricula[].class);
            if (matriculas == null) {
                return Optional.empty();
            }
            List<String> concluidos = java.util.Arrays.stream(matriculas)
                    .filter(m -> "CONCLUIDO".equals(m.status)).map(m -> m.cursoTitulo).toList();
            List<String> andamento = java.util.Arrays.stream(matriculas)
                    .filter(m -> "EM_ANDAMENTO".equals(m.status)).map(m -> m.cursoTitulo).toList();
            return Optional.of(new PerfilDoColaborador(alunoId, concluidos, andamento));
        } catch (Exception e) {
            // Perfil e um enriquecimento: sem ele a recomendacao segue, so menos personalizada.
            LOG.warn("Nao foi possivel obter o perfil do aluno {}: {}", alunoId, e.getMessage());
            return Optional.empty();
        }
    }

    // So os campos de interesse de GET /api/matriculas/aluno/{id}.
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public static class Matricula {
        public String cursoTitulo;
        public String status;
    }
}
