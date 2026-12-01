package com.example.grupo_1_gameeducator.treinamento.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.example.grupo_1_gameeducator.treinamento.PublicacaoIndisponivelException;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoTreinamento;
import com.example.grupo_1_gameeducator.treinamento.adapter.rabbit.FilasDeTreinamento;
import com.example.grupo_1_gameeducator.treinamento.adapter.rabbit.PublicadorDePedidosRabbit;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

// AF (RNF02): o publicador manda mensagem PERSISTENTE para a fila certa e traduz falha do broker.
class PublicadorDePedidosRabbitTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final PublicadorDePedidosRabbit publicador = new PublicadorDePedidosRabbit(rabbit, new ObjectMapper());
    private final SolicitacaoTreinamento pedido =
            SolicitacaoTreinamento.nova("admin@empresa.com", 7, true, Instant.parse("2026-12-01T10:00:00Z"));

    @Test
    @DisplayName("Publica no exchange padrao com routing key ml.training.requests, em JSON e persistente")
    void publicaPersistenteNaFilaDePedidos() {
        publicador.publicar(pedido);

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).send(eq(""), eq("ml.training.requests"), captor.capture());
        Message m = captor.getValue();
        String corpo = new String(m.getBody(), StandardCharsets.UTF_8);

        assertEquals(MessageDeliveryMode.PERSISTENT, m.getMessageProperties().getDeliveryMode());
        assertEquals(MessageProperties.CONTENT_TYPE_JSON, m.getMessageProperties().getContentType());
        assertEquals(pedido.getId(), m.getMessageProperties().getCorrelationId());
        assertTrue(corpo.contains("\"id\":\"" + pedido.getId() + "\""), corpo);
        assertTrue(corpo.contains("\"semente\":7"), corpo);
        assertTrue(corpo.contains("\"simularFalha\":true"), corpo);
    }

    @Test
    @DisplayName("Broker fora vira PublicacaoIndisponivelException (o caso de uso trata)")
    void brokerForaViraExcecaoDoDominio() {
        doThrow(new AmqpConnectException(new java.io.IOException("recusado")))
                .when(rabbit).send(any(String.class), any(String.class), any(Message.class));

        assertThrows(PublicacaoIndisponivelException.class, () -> publicador.publicar(pedido));
    }

    @Test
    @DisplayName("Nomes da topologia batem com os do worker Python")
    void nomesDasFilas() {
        assertEquals("ml.training.requests", FilasDeTreinamento.PEDIDOS);
        assertEquals("ml.training.requests.dlq", FilasDeTreinamento.DLQ);
        assertEquals("ml.training.results", FilasDeTreinamento.RESULTADOS);
    }
}
