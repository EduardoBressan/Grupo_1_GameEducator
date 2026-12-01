package br.edu.facens.agent.recomendacao.adapter.http;

import br.edu.facens.agent.recomendacao.BuscaIndisponivelException;
import br.edu.facens.agent.recomendacao.DocumentSearchPort;
import br.edu.facens.agent.recomendacao.Trecho;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;

// RF03/RNF04: adapter de saida que chama GET /rag/search do ia-service. Timeout curto: servico fora ou lento
// vira BuscaIndisponivelException e a recomendacao degrada, sem derrubar o agent-service.
@Component
public class DocumentSearchHttp implements DocumentSearchPort {

    private final RestClient http;

    public DocumentSearchHttp(@Value("${ia.base-url:http://localhost:8000}") String baseUrl,
                              @Value("${ia.timeout-ms:2000}") long timeoutMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofMillis(timeoutMs));
        fabrica.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(fabrica).build();
    }

    @Override
    public List<Trecho> buscar(String consulta, int quantidade) {
        RespostaBusca resposta;
        try {
            // Variaveis de URI sao codificadas pelo RestClient: a consulta do usuario nunca vira parte da URL "crua".
            resposta = http.get().uri("/rag/search?q={q}&k={k}", consulta, quantidade)
                    .retrieve().body(RespostaBusca.class);
        } catch (RestClientException e) {
            throw new BuscaIndisponivelException("Servico de busca nao respondeu: " + e.getMessage(), e);
        }
        if (resposta == null || resposta.resultados == null) {
            throw new BuscaIndisponivelException("Servico de busca respondeu sem resultados.");
        }
        return resposta.resultados.stream()
                .map(r -> new Trecho(r.documento, r.titulo, r.secao, r.trecho, r.score))
                .toList();
    }

    // Formato do JSON do FastAPI (ia-service/app/rag/router.py).
    public static class RespostaBusca {
        public String consulta;
        public List<ResultadoBusca> resultados;
    }

    public static class ResultadoBusca {
        public String documento;
        public String titulo;
        public String secao;
        public String trecho;
        public double score;
    }
}
