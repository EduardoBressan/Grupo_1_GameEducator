package com.example.grupo_1_gameeducator.treinamento.adapter.rabbit;

import com.example.grupo_1_gameeducator.treinamento.TreinamentoApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// AF (RNF02): se o broker estava fora quando o pedido chegou, este job o publica quando o broker voltar.
@Component
@ConditionalOnProperty(name = "treinamento.rabbit.habilitado", havingValue = "true")
public class ReenvioAgendado {

    private static final Logger LOG = LoggerFactory.getLogger(ReenvioAgendado.class);

    private final TreinamentoApi treinamento;

    public ReenvioAgendado(TreinamentoApi treinamento) {
        this.treinamento = treinamento;
    }

    @Scheduled(fixedDelayString = "${treinamento.reenvio-ms:15000}", initialDelayString = "${treinamento.reenvio-ms:15000}")
    public void reenviar() {
        int reenviados = treinamento.reenviarPendentes(10);
        if (reenviados > 0) {
            LOG.info("{} pedido(s) de treinamento reenviado(s) ao broker.", reenviados);
        }
    }
}
