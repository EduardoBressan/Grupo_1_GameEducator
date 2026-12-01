package com.example.grupo_1_gameeducator.treinamento.adapter.rabbit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.grupo_1_gameeducator.treinamento.PublicacaoIndisponivelException;
import com.example.grupo_1_gameeducator.treinamento.PublicadorDePedidos;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoTreinamento;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

// AF (RF05/RNF02): publica o pedido em ml.training.requests. Mensagem persistente em fila duravel:
// sobrevive a reinicio do broker e espera ate um worker pegar.
@Component
@ConditionalOnProperty(name = "treinamento.rabbit.habilitado", havingValue = "true")
public class PublicadorDePedidosRabbit implements PublicadorDePedidos {

    private final RabbitTemplate rabbit;
    private final ObjectMapper json;

    public PublicadorDePedidosRabbit(RabbitTemplate rabbit, ObjectMapper json) {
        this.rabbit = rabbit;
        this.json = json;
    }

    @Override
    public void publicar(SolicitacaoTreinamento s) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("id", s.getId());
        corpo.put("solicitadoPor", s.getSolicitadoPor());
        corpo.put("semente", s.getSemente());
        corpo.put("simularFalha", s.isSimularFalha());

        try {
            Message mensagem = MessageBuilder
                    .withBody(json.writeValueAsString(corpo).getBytes(StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .setCorrelationId(s.getId())
                    .build();
            rabbit.send("", FilasDeTreinamento.PEDIDOS, mensagem);
        } catch (AmqpException | JsonProcessingException e) {
            throw new PublicacaoIndisponivelException("RabbitMQ nao aceitou o pedido: " + e.getMessage(), e);
        }
    }
}
