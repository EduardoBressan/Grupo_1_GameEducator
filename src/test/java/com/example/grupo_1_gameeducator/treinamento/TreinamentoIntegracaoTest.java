package com.example.grupo_1_gameeducator.treinamento;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// AF (RF05/RNF02): Core inteiro (Spring + H2) SEM RabbitMQ (treinamento.rabbit.habilitado ausente = false).
// E exatamente a situacao "broker fora do ar": o pedido tem que ser aceito, gravado e consultavel.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TreinamentoIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TreinamentoApi treinamento;

    @Autowired
    private ObjectMapper json;

    @Test
    @DisplayName("POST responde 202 Accepted com Location, status PENDENTE e sem erro mesmo sem broker")
    void aceitaSemBroker() throws Exception {
        mockMvc.perform(post("/api/v1/treinamentos"))
                .andExpect(status().isAccepted())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.enviadaAoBroker").value(false))
                .andExpect(jsonPath("$.solicitadoPor").value("anonimo"));
    }

    @Test
    @DisplayName("O pedido aceito pode ser consultado e aparece na listagem")
    void consultaEListagem() throws Exception {
        String corpo = mockMvc.perform(post("/api/v1/treinamentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semente\": 9}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(corpo).get("id").asText();

        mockMvc.perform(get("/api/v1/treinamentos/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE"));
        mockMvc.perform(get("/api/v1/treinamentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    @DisplayName("Resultado do worker (via porta de entrada) muda o status que o GET devolve")
    void resultadoDoWorkerAtualizaOStatus() throws Exception {
        String corpo = mockMvc.perform(post("/api/v1/treinamentos")).andReturn().getResponse().getContentAsString();
        JsonNode no = json.readTree(corpo);
        String id = no.get("id").asText();

        treinamento.registrarResultado(new ResultadoDeTreinamento(id, StatusTreinamento.EM_EXECUCAO, null, null, null));
        mockMvc.perform(get("/api/v1/treinamentos/{id}", id)).andExpect(jsonPath("$.status").value("EM_EXECUCAO"));

        treinamento.registrarResultado(new ResultadoDeTreinamento(id, StatusTreinamento.CONCLUIDO, "v7", 0.94, null));
        mockMvc.perform(get("/api/v1/treinamentos/{id}", id))
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.versaoModelo").value("v7"))
                .andExpect(jsonPath("$.acuracia").value(0.94));
    }

    @Test
    @DisplayName("Id inexistente responde 404; semente fora do limite responde 400")
    void erros() throws Exception {
        mockMvc.perform(get("/api/v1/treinamentos/{id}", "nao-existe")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/treinamentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semente\": -5}"))
                .andExpect(status().isBadRequest());
    }
}
