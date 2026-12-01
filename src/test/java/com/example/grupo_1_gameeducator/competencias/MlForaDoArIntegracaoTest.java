package com.example.grupo_1_gameeducator.competencias;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.grupo_1_gameeducator.domain.Aluno;
import com.example.grupo_1_gameeducator.repository.AlunoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// AF (RNF01): o Core inteiro (Spring + H2) com o ml fora do ar. A URL aponta para uma porta sem ninguem escutando.
@SpringBootTest(properties = {
        "ia.base-url=http://127.0.0.1:1",
        "ia.classificacao-timeout-ms=500"
})
@AutoConfigureMockMvc
@Transactional
class MlForaDoArIntegracaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AlunoRepository alunoRepository;

    @Test
    @DisplayName("Com o ML fora do ar, POST /classificacao responde 200 com origem INDISPONIVEL")
    void classificacaoRespondeDegradada() throws Exception {
        Aluno aluno = alunoRepository.save(new Aluno("Ana", "ana.af.ml@teste.com"));

        mockMvc.perform(post("/api/v1/colaboradores/{id}/classificacao", aluno.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mesesExperiencia\": 12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("INDISPONIVEL"))
                .andExpect(jsonPath("$.classificado").value(false))
                .andExpect(jsonPath("$.nivel").doesNotExist());
    }

    @Test
    @DisplayName("Corpo vazio e aceito (todos os campos sao opcionais)")
    void corpoVazio() throws Exception {
        Aluno aluno = alunoRepository.save(new Aluno("Bia", "bia.af.ml@teste.com"));

        mockMvc.perform(post("/api/v1/colaboradores/{id}/classificacao", aluno.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("INDISPONIVEL"));
    }

    @Test
    @DisplayName("Colaborador inexistente responde 404")
    void colaboradorInexistente() throws Exception {
        mockMvc.perform(post("/api/v1/colaboradores/{id}/classificacao", 999999))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Valor fora do limite responde 400")
    void valorInvalido() throws Exception {
        Aluno aluno = alunoRepository.save(new Aluno("Caio", "caio.af.ml@teste.com"));

        mockMvc.perform(post("/api/v1/colaboradores/{id}/classificacao", aluno.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horasEstudoSemana\": 500}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Cadastro (RF01) segue funcionando com o ML fora do ar")
    void cadastroNaoDependeDoMl() throws Exception {
        alunoRepository.save(new Aluno("Davi", "davi.af.ml@teste.com"));

        mockMvc.perform(get("/api/alunos"))
                .andExpect(status().isOk());
        assertEquals(1, alunoRepository.findAll().stream()
                .filter(a -> "davi.af.ml@teste.com".equals(a.getEmail())).count());
    }
}
