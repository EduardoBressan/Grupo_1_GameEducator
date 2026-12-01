package com.example.grupo_1_gameeducator.treinamento.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.grupo_1_gameeducator.treinamento.ResultadoDeTreinamento;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoTreinamento;
import com.example.grupo_1_gameeducator.treinamento.StatusTreinamento;
import com.example.grupo_1_gameeducator.treinamento.TreinamentoApi;
import com.example.grupo_1_gameeducator.treinamento.adapter.rabbit.ResultadosListener;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

// AF (RF05): o listener entende exatamente o JSON que o ia-service/app/worker.py publica.
class ResultadosListenerTest {

    private final List<ResultadoDeTreinamento> recebidos = new ArrayList<>();
    // Fake da porta de entrada: so guarda o que o listener entregou.
    private final TreinamentoApi api = new TreinamentoApi() {
        public SolicitacaoTreinamento solicitar(String por, Integer semente, boolean simularFalha) {
            throw new UnsupportedOperationException();
        }

        public SolicitacaoTreinamento consultar(String id) {
            throw new UnsupportedOperationException();
        }

        public List<SolicitacaoTreinamento> listar() {
            throw new UnsupportedOperationException();
        }

        public void registrarResultado(ResultadoDeTreinamento resultado) {
            recebidos.add(resultado);
        }

        public int reenviarPendentes(long minimoSegundos) {
            throw new UnsupportedOperationException();
        }
    };

    private final ResultadosListener listener = new ResultadosListener(api, new ObjectMapper());

    private static Message mensagem(String corpo) {
        return new Message(corpo.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    @Test
    @DisplayName("Entende CONCLUIDO com os nomes de campo do worker Python")
    void concluido() {
        listener.receber(mensagem("""
                {"id": "abc", "status": "CONCLUIDO", "versaoModelo": "20261201100000",
                 "acuraciaTeste": 0.94, "f1MacroTeste": 0.93}"""));

        assertEquals(1, recebidos.size());
        ResultadoDeTreinamento r = recebidos.get(0);
        assertEquals("abc", r.id());
        assertEquals(StatusTreinamento.CONCLUIDO, r.status());
        assertEquals("20261201100000", r.versaoModelo());
        assertEquals(0.94, r.acuracia());
        assertNull(r.erro());
    }

    @Test
    @DisplayName("Entende EM_EXECUCAO (com campo tentativa extra) e FALHOU")
    void emExecucaoEFalhou() {
        listener.receber(mensagem("{\"id\": \"abc\", \"status\": \"EM_EXECUCAO\", \"tentativa\": 2}"));
        listener.receber(mensagem("{\"id\": \"abc\", \"status\": \"FALHOU\", \"erro\": \"boom\"}"));

        assertEquals(StatusTreinamento.EM_EXECUCAO, recebidos.get(0).status());
        assertEquals(StatusTreinamento.FALHOU, recebidos.get(1).status());
        assertEquals("boom", recebidos.get(1).erro());
    }

    @Test
    @DisplayName("Mensagem ilegivel e descartada sem lancar excecao (nao entra em laco de reentrega)")
    void lixoEDescartado() {
        listener.receber(mensagem("isto nao e json"));
        listener.receber(mensagem("{}"));
        listener.receber(mensagem("{\"id\": \"abc\", \"status\": \"INVENTADO\"}"));

        assertTrue(recebidos.isEmpty());
    }
}
