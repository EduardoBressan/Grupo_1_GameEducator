package com.example.grupo_1_gameeducator.treinamento.adapter.rabbit;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// AF (RF05/RNF02): topologia do RabbitMQ. So existe com treinamento.rabbit.habilitado=true (compose);
// nos testes e no perfil h2 nada disso sobe e o Core nao tenta falar com broker.
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "treinamento.rabbit.habilitado", havingValue = "true")
public class RabbitTreinamentoConfig {

    @Bean
    Queue filaDlq() {
        return QueueBuilder.durable(FilasDeTreinamento.DLQ).build();
    }

    // Pedido que o worker recusa (nack sem requeue) cai na DLQ via exchange padrao.
    @Bean
    Queue filaPedidos() {
        return QueueBuilder.durable(FilasDeTreinamento.PEDIDOS)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FilasDeTreinamento.DLQ)
                .build();
    }

    @Bean
    Queue filaResultados() {
        return QueueBuilder.durable(FilasDeTreinamento.RESULTADOS).build();
    }
}
