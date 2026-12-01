package br.edu.facens.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

// AF: todo pedido ganha um X-Correlation-Id (ou mantem o que veio). Ele segue para os servicos e volta na resposta,
// o que permite achar o mesmo pedido nos logs do Gateway, do Core e do agent-service.
@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    public static final String CABECALHO = "X-Correlation-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String existente = exchange.getRequest().getHeaders().getFirst(CABECALHO);
        String id = (existente == null || existente.isBlank()) ? UUID.randomUUID().toString() : existente;

        ServerHttpRequest request = exchange.getRequest().mutate().header(CABECALHO, id).build();
        exchange.getResponse().getHeaders().set(CABECALHO, id);
        return chain.filter(exchange.mutate().request(request).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
