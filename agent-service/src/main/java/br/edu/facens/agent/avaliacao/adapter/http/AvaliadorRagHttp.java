package br.edu.facens.agent.avaliacao.adapter.http;

import br.edu.facens.agent.avaliacao.AvaliadorIndisponivelException;
import br.edu.facens.agent.avaliacao.AvaliadorRagPort;
import br.edu.facens.agent.avaliacao.ExecucaoRag;
import br.edu.facens.agent.avaliacao.ResultadoDaAvaliacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Adapter de saida para o avaliacao-service (FastAPI + RAGAS).
// O contrato e o mesmo da V5.3.2: POST /experiments/run e GET /experiments/{id}.
// O calculo e assincrono la: aqui so se inicia e se consulta, nunca se espera a nota.
@Component
public class AvaliadorRagHttp implements AvaliadorRagPort {

    private final RestClient http;

    public AvaliadorRagHttp(@Value("${avaliacao.base-url:http://localhost:8002}") String baseUrl,
                            @Value("${avaliacao.timeout-ms:5000}") long timeoutMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofMillis(timeoutMs));
        fabrica.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(fabrica).build();
    }

    @Override
    public String iniciar(ExecucaoRag execucao, String referencia) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("trace_id", execucao.id());
        corpo.put("question", execucao.pergunta());
        corpo.put("answer", execucao.resposta());
        corpo.put("contexts", execucao.contextos());
        corpo.put("reference", referencia == null ? "" : referencia);

        RespostaInicio resposta;
        try {
            resposta = http.post().uri("/experiments/run").body(corpo).retrieve().body(RespostaInicio.class);
        } catch (RestClientException e) {
            throw new AvaliadorIndisponivelException("Servico de avaliacao nao respondeu: " + e.getMessage(), e);
        }
        if (resposta == null || resposta.id == null || resposta.id.isBlank()) {
            throw new AvaliadorIndisponivelException("Servico de avaliacao respondeu sem identificador.");
        }
        return resposta.id;
    }

    @Override
    public ResultadoDaAvaliacao consultar(String avaliacaoId) {
        RespostaAvaliacao resposta;
        try {
            resposta = http.get().uri("/experiments/{id}", avaliacaoId).retrieve().body(RespostaAvaliacao.class);
        } catch (RestClientException e) {
            throw new AvaliadorIndisponivelException("Servico de avaliacao nao respondeu: " + e.getMessage(), e);
        }
        if (resposta == null) {
            throw new AvaliadorIndisponivelException("Servico de avaliacao respondeu vazio.");
        }
        return new ResultadoDaAvaliacao(
                resposta.id,
                resposta.execucao_id,
                ResultadoDaAvaliacao.Status.de(resposta.status),
                resposta.metricas_pedidas == null ? List.of() : resposta.metricas_pedidas,
                notasValidas(resposta.notas),
                resposta.referencia_informada,
                resposta.motivo,
                resposta.erro);
    }

    // Metrica sem nota numerica entre 0 e 1 fica de fora: o front mostra "nao calculada"
    // em vez de um zero que ninguem mediu.
    private static Map<String, Double> notasValidas(Map<String, Object> notas) {
        Map<String, Double> validas = new HashMap<>();
        if (notas == null) {
            return validas;
        }
        notas.forEach((metrica, valor) -> {
            if (valor instanceof Number numero) {
                double nota = numero.doubleValue();
                if (!Double.isNaN(nota) && nota >= 0 && nota <= 1) {
                    validas.put(metrica, nota);
                }
            }
        });
        return validas;
    }

    // Formato do JSON do avaliacao-service (avaliacao-service/app/main.py).
    public static class RespostaInicio {
        public String id;
        public String status;
    }

    public static class RespostaAvaliacao {
        public String id;
        public String execucao_id;
        public String status;
        public List<String> metricas_pedidas;
        public Map<String, Object> notas;
        public boolean referencia_informada;
        public String motivo;
        public String erro;
    }
}
