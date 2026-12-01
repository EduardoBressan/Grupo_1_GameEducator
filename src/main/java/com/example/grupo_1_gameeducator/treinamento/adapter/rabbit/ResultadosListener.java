package com.example.grupo_1_gameeducator.treinamento.adapter.rabbit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.grupo_1_gameeducator.treinamento.ResultadoDeTreinamento;
import com.example.grupo_1_gameeducator.treinamento.StatusTreinamento;
import com.example.grupo_1_gameeducator.treinamento.TreinamentoApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

// AF (RF05): consome ml.training.results e atualiza o andamento do pedido (eventos assincronos do worker).
// Mensagem ilegivel e registrada e descartada: devolve-la a fila so geraria um laco infinito.
@Component
@ConditionalOnProperty(name = "treinamento.rabbit.habilitado", havingValue = "true")
public class ResultadosListener {

    private static final Logger LOG = LoggerFactory.getLogger(ResultadosListener.class);

    private final TreinamentoApi treinamento;
    private final ObjectMapper json;

    public ResultadosListener(TreinamentoApi treinamento, ObjectMapper json) {
        this.treinamento = treinamento;
        this.json = json;
    }

    @RabbitListener(queues = FilasDeTreinamento.RESULTADOS)
    public void receber(Message mensagem) {
        ResultadoDeTreinamento resultado;
        try {
            resultado = converter(new String(mensagem.getBody(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            LOG.error("Mensagem de resultado ilegivel, descartada: {}", e.getMessage());
            return;
        }
        treinamento.registrarResultado(resultado);
    }

    // Visivel ao pacote para teste: formato igual ao publicado por ia-service/app/worker.py.
    ResultadoDeTreinamento converter(String corpo) throws java.io.IOException {
        JsonNode no = json.readTree(corpo);
        String id = no.path("id").asText(null);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("resultado sem id");
        }
        StatusTreinamento status = StatusTreinamento.valueOf(no.path("status").asText());
        return new ResultadoDeTreinamento(
                id,
                status,
                no.hasNonNull("versaoModelo") ? no.get("versaoModelo").asText() : null,
                no.hasNonNull("acuraciaTeste") ? no.get("acuraciaTeste").asDouble() : null,
                no.hasNonNull("erro") ? no.get("erro").asText() : null);
    }
}
