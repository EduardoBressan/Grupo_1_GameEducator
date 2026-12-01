package com.example.grupo_1_gameeducator.controller;

import com.example.grupo_1_gameeducator.competencias.Classificacao;
import com.example.grupo_1_gameeducator.competencias.ColaboradorNaoEncontradoException;
import com.example.grupo_1_gameeducator.competencias.CompetenciasApi;
import com.example.grupo_1_gameeducator.dto.ClassificacaoRequestDTO;
import com.example.grupo_1_gameeducator.dto.ClassificacaoResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Camada: CONTROLLER. Classificacao do nivel de competencia por ML (AF, RF02).
// Sempre responde 200 quando o colaborador existe: com o ML fora, vem origem INDISPONIVEL (RNF01).
@RestController
@RequestMapping("/api/v1/colaboradores")
@Tag(name = "Competencias")
public class CompetenciaRestController {

    private final CompetenciasApi competencias;

    public CompetenciaRestController(CompetenciasApi competencias) {
        this.competencias = competencias;
    }

    @PostMapping("/{id}/classificacao")
    @Operation(summary = "Classificar o nivel de competencia do colaborador (ML em Python)")
    public ClassificacaoResponseDTO classificar(@PathVariable Long id,
                                                @RequestBody(required = false) @Valid ClassificacaoRequestDTO pedido) {
        ClassificacaoRequestDTO dados = pedido != null ? pedido : new ClassificacaoRequestDTO();
        Classificacao resultado = competencias.classificar(id, dados.getMesesExperiencia(),
                dados.getHorasEstudoSemana(), dados.getConheceRest(), dados.getConheceBd());
        return toDTO(resultado);
    }

    // Local ao controller: tem prioridade sobre o handler generico (que responderia 400).
    @ExceptionHandler(ColaboradorNaoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> naoEncontrado(ColaboradorNaoEncontradoException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", 404, "erro", ex.getMessage()));
    }

    private ClassificacaoResponseDTO toDTO(Classificacao r) {
        String mensagem = r.isClassificado()
                ? "Nivel classificado pelo modelo de ML."
                : "Classificacao indisponivel no momento. Cadastro, matricula e demais funcoes continuam funcionando.";
        return new ClassificacaoResponseDTO(r.getAlunoId(), r.getOrigem().name(), r.isClassificado(),
                r.getNivel(), r.getProbabilidades(), r.getVersaoDoModelo(), mensagem);
    }
}
