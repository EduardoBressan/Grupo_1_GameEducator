package com.example.grupo_1_gameeducator.competencias.adapter.http;

import com.example.grupo_1_gameeducator.competencias.ClassificadorDeCompetencia;
import com.example.grupo_1_gameeducator.competencias.ClassificadorIndisponivelException;
import com.example.grupo_1_gameeducator.competencias.PerfilDeCompetencia;
import com.example.grupo_1_gameeducator.competencias.ResultadoMl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

// AF (RNF01): adapter de saida que chama POST /classificar do ia-service.
// Timeout de 1,5 s por padrao: o orcamento total da requisicao e 2 s (p95), entao o ML nunca pode segura-la alem disso.
@Component
public class ClassificadorDeCompetenciaHttp implements ClassificadorDeCompetencia {

    private final RestClient http;

    public ClassificadorDeCompetenciaHttp(@Value("${ia.base-url:http://localhost:8000}") String baseUrl,
                                          @Value("${ia.classificacao-timeout-ms:1500}") long timeoutMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofMillis(timeoutMs));
        fabrica.setReadTimeout(Duration.ofMillis(timeoutMs));

        this.http = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(fabrica)
                .build();
    }

    @Override
    public ResultadoMl classificar(PerfilDeCompetencia perfil) {
        RespostaMl resposta;
        try {
            resposta = http.post()
                    .uri("/classificar")
                    .body(corpo(perfil))
                    .retrieve()
                    .body(RespostaMl.class);
        } catch (RestClientException e) {
            throw new ClassificadorIndisponivelException("Servico de ML nao respondeu: " + e.getMessage(), e);
        }

        if (resposta == null || resposta.nivel == null) {
            throw new ClassificadorIndisponivelException("Servico de ML respondeu sem nivel.");
        }
        Object versaoBruta = resposta.modelo != null ? resposta.modelo.get("versao") : null;
        String versao = versaoBruta != null ? versaoBruta.toString() : null;
        return new ResultadoMl(resposta.nivel,
                resposta.probabilidades != null ? resposta.probabilidades : Map.of(), versao);
    }

    // Nomes iguais aos do pydantic em ia-service/app/classificacao/router.py.
    private Map<String, Object> corpo(PerfilDeCompetencia perfil) {
        return Map.of(
                "meses_experiencia", perfil.mesesExperiencia(),
                "cursos_concluidos", perfil.cursosConcluidos(),
                "media_avaliacoes", perfil.mediaAvaliacoes(),
                "horas_estudo_semana", perfil.horasEstudoSemana(),
                "conhece_rest", perfil.conheceRest(),
                "conhece_bd", perfil.conheceBd());
    }

    // Formato do JSON devolvido pelo FastAPI. "modelo" tem outros campos (acuracia etc.); so a versao interessa.
    public static class RespostaMl {
        public String nivel;
        public Map<String, Double> probabilidades;
        public Map<String, Object> modelo;
    }
}
