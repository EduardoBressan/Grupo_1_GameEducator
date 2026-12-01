package br.edu.facens.agent.avaliacao.adapter.web;

import br.edu.facens.agent.avaliacao.AvaliacaoApi;
import br.edu.facens.agent.avaliacao.AvaliacaoInvalidaException;
import br.edu.facens.agent.avaliacao.AvaliadorIndisponivelException;
import br.edu.facens.agent.avaliacao.ExecucaoNaoEncontradaException;
import br.edu.facens.agent.seguranca.JwtFiltro;
import br.edu.facens.agent.seguranca.Sessao;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// RF06 (qualidade do RAG): /api/v1/avaliacoes. Chega pelo Gateway, que ja validou o JWT;
// o filtro do agent-service valida de novo (defesa em profundidade).
@RestController
@RequestMapping("/api/v1/avaliacoes")
public class AvaliacaoController {

    private final AvaliacaoApi avaliacoes;

    public AvaliacaoController(AvaliacaoApi avaliacoes) {
        this.avaliacoes = avaliacoes;
    }

    // Execucoes do RAG que podem ser avaliadas (do proprio usuario; o ADMIN ve todas).
    @GetMapping("/execucoes")
    public List<AvaliacaoDTOs.ExecucaoResponse> execucoes(
            @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return avaliacoes.execucoes(sessao).stream().map(AvaliacaoDTOs.ExecucaoResponse::de).toList();
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> avaliar(
            @RequestBody AvaliacaoDTOs.AvaliacaoRequest pedido,
            @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        String id = avaliacoes.avaliar(sessao, pedido.execucaoId, pedido.referencia);
        // 202: a nota nao existe ainda; o cliente consulta depois.
        return ResponseEntity.accepted().body(Map.of("avaliacaoId", id, "status", "EXECUTANDO"));
    }

    @GetMapping("/{avaliacaoId}")
    public AvaliacaoDTOs.ResultadoResponse consultar(
            @PathVariable String avaliacaoId,
            @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return AvaliacaoDTOs.ResultadoResponse.de(avaliacoes.consultar(sessao, avaliacaoId));
    }

    @ExceptionHandler(ExecucaoNaoEncontradaException.class)
    public ResponseEntity<Map<String, Object>> naoEncontrada(ExecucaoNaoEncontradaException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("status", 404, "erro", e.getMessage()));
    }

    @ExceptionHandler(AvaliacaoInvalidaException.class)
    public ResponseEntity<Map<String, Object>> invalida(AvaliacaoInvalidaException e) {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "erro", e.getMessage()));
    }

    @ExceptionHandler(AvaliadorIndisponivelException.class)
    public ResponseEntity<Map<String, Object>> indisponivel(AvaliadorIndisponivelException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", 503, "erro", "Servico de avaliacao indisponivel no momento."));
    }
}
