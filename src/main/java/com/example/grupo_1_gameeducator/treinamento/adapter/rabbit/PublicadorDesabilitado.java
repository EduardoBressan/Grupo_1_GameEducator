package com.example.grupo_1_gameeducator.treinamento.adapter.rabbit;

import com.example.grupo_1_gameeducator.treinamento.PublicacaoIndisponivelException;
import com.example.grupo_1_gameeducator.treinamento.PublicadorDePedidos;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoTreinamento;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Perfil sem RabbitMQ (testes, h2 local): o pedido e aceito e fica PENDENTE, exatamente como se o broker estivesse fora.
@Component
@ConditionalOnProperty(name = "treinamento.rabbit.habilitado", havingValue = "false", matchIfMissing = true)
public class PublicadorDesabilitado implements PublicadorDePedidos {

    @Override
    public void publicar(SolicitacaoTreinamento solicitacao) {
        throw new PublicacaoIndisponivelException("Mensageria desabilitada neste perfil.");
    }
}
