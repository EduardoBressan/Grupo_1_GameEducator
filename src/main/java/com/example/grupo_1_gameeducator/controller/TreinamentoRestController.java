package com.example.grupo_1_gameeducator.controller;

import com.example.grupo_1_gameeducator.acesso.Sessao;
import com.example.grupo_1_gameeducator.acesso.adapter.web.JwtFiltro;
import com.example.grupo_1_gameeducator.dto.TreinamentoRequestDTO;
import com.example.grupo_1_gameeducator.dto.TreinamentoResponseDTO;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoNaoEncontradaException;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoTreinamento;
import com.example.grupo_1_gameeducator.treinamento.TreinamentoApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

import java.net.URI;
import java.util.List;
import java.util.Map;

// Camada: CONTROLLER. Treinamento assincrono do modelo de ML (AF, RF05/RNF02). Somente ADMIN (regra no modulo acesso).
// POST responde 202 Accepted: o pedido foi ACEITO e gravado, nao concluido. O andamento e consultado por GET.
@RestController
@RequestMapping("/api/v1/treinamentos")
@Tag(name = "Treinamento")
public class TreinamentoRestController {

    private final TreinamentoApi treinamento;

    public TreinamentoRestController(TreinamentoApi treinamento) {
        this.treinamento = treinamento;
    }

    @PostMapping
    @Operation(summary = "Solicitar treinamento do modelo (assincrono, via RabbitMQ)")
    public ResponseEntity<TreinamentoResponseDTO> solicitar(
            @RequestBody(required = false) @Valid TreinamentoRequestDTO pedido,
            @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO, required = false) Sessao sessao) {
        TreinamentoRequestDTO dados = pedido != null ? pedido : new TreinamentoRequestDTO();
        String quem = sessao != null ? sessao.email() : "anonimo";

        SolicitacaoTreinamento criada = treinamento.solicitar(quem, dados.getSemente(), dados.isSimularFalha());

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .location(URI.create("/api/v1/treinamentos/" + criada.getId()))
                .body(toDTO(criada));
    }

    @GetMapping
    @Operation(summary = "Listar pedidos de treinamento (mais recentes primeiro)")
    public List<TreinamentoResponseDTO> listar() {
        return treinamento.listar().stream().map(this::toDTO).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar o andamento de um pedido de treinamento")
    public TreinamentoResponseDTO consultar(@PathVariable String id) {
        return toDTO(treinamento.consultar(id));
    }

    // Local ao controller: tem prioridade sobre o handler generico (que responderia 400).
    @ExceptionHandler(SolicitacaoNaoEncontradaException.class)
    public ResponseEntity<Map<String, Object>> naoEncontrada(SolicitacaoNaoEncontradaException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("status", 404, "erro", ex.getMessage()));
    }

    private TreinamentoResponseDTO toDTO(SolicitacaoTreinamento s) {
        String mensagem = switch (s.getStatus()) {
            case PENDENTE -> s.isPublicada()
                    ? "Pedido aceito e na fila; sera processado quando um worker estiver disponivel."
                    : "Pedido aceito e gravado; o envio a fila sera refeito automaticamente.";
            case EM_EXECUCAO -> "Treinamento em andamento.";
            case CONCLUIDO -> "Treinamento concluido; o novo modelo ja esta em uso.";
            case FALHOU -> "Treinamento falhou apos as tentativas; o modelo anterior continua em uso.";
        };
        return new TreinamentoResponseDTO(s.getId(), s.getStatus().name(), s.getSolicitadoPor(), s.getCriadaEm(),
                s.getAtualizadaEm(), s.isPublicada(), s.getVersaoModelo(), s.getAcuracia(), s.getErro(), mensagem);
    }
}
