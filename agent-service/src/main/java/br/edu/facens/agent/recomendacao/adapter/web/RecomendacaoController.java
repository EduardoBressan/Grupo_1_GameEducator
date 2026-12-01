package br.edu.facens.agent.recomendacao.adapter.web;

import br.edu.facens.agent.recomendacao.AcessoNegadoException;
import br.edu.facens.agent.recomendacao.PedidoInvalidoException;
import br.edu.facens.agent.recomendacao.RecomendacaoApi;
import br.edu.facens.agent.seguranca.JwtFiltro;
import br.edu.facens.agent.seguranca.Sessao;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// RF03: POST /api/v1/recomendacoes. Chega aqui pelo Gateway (que ja validou o JWT); o filtro daqui valida de novo.
@RestController
@RequestMapping("/api/v1/recomendacoes")
public class RecomendacaoController {

    private final RecomendacaoApi recomendacoes;

    public RecomendacaoController(RecomendacaoApi recomendacoes) {
        this.recomendacoes = recomendacoes;
    }

    @PostMapping
    public RecomendacaoResponseDTO recomendar(@RequestBody RecomendacaoRequestDTO pedido,
                                              @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return RecomendacaoResponseDTO.de(recomendacoes.recomendar(sessao, pedido.alunoId, pedido.objetivo));
    }

    @ExceptionHandler(AcessoNegadoException.class)
    public ResponseEntity<Map<String, Object>> negado(AcessoNegadoException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("status", 403, "erro", e.getMessage()));
    }

    @ExceptionHandler(PedidoInvalidoException.class)
    public ResponseEntity<Map<String, Object>> invalido(PedidoInvalidoException e) {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "erro", e.getMessage()));
    }
}
