package br.edu.facens.agent.agente.adapter.web;

import br.edu.facens.agent.agente.AcaoNegadaException;
import br.edu.facens.agent.agente.AgenteApi;
import br.edu.facens.agent.agente.PerguntaInvalidaException;
import br.edu.facens.agent.agente.PropostaJaDecididaException;
import br.edu.facens.agent.agente.PropostaNaoEncontradaException;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// RF04/RNF03: conversa com o agente e autorizacao das acoes. Tudo exige JWT (filtro do servico).
@RestController
@RequestMapping("/api/v1/agente")
public class AgenteController {

    private final AgenteApi agente;

    public AgenteController(AgenteApi agente) {
        this.agente = agente;
    }

    @PostMapping("/conversas")
    public AgenteDTOs.RespostaDTO conversar(@RequestBody AgenteDTOs.PerguntaDTO corpo,
                                           @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return AgenteDTOs.de(agente.conversar(sessao, corpo.pergunta()));
    }

    @GetMapping("/propostas")
    public List<AgenteDTOs.PropostaDTO> propostas(@RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return agente.propostasDe(sessao).stream().map(AgenteDTOs::de).toList();
    }

    // A autorizacao explicita do usuario (RF04): sem esta chamada, nada e executado.
    @PostMapping("/propostas/{id}/aprovar")
    public AgenteDTOs.PropostaDTO aprovar(@PathVariable String id,
                                          @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return AgenteDTOs.de(agente.aprovar(sessao, id));
    }

    @PostMapping("/propostas/{id}/recusar")
    public AgenteDTOs.PropostaDTO recusar(@PathVariable String id,
                                          @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return AgenteDTOs.de(agente.recusar(sessao, id));
    }

    @GetMapping("/auditoria")
    public List<AgenteDTOs.EventoDTO> auditoria(@RequestParam(defaultValue = "50") int quantidade,
                                                @RequestAttribute(name = JwtFiltro.ATRIBUTO_SESSAO) Sessao sessao) {
        return agente.auditoria(sessao, quantidade).stream().map(AgenteDTOs::de).toList();
    }

    @ExceptionHandler(PropostaNaoEncontradaException.class)
    public ResponseEntity<Map<String, Object>> naoEncontrada(PropostaNaoEncontradaException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("status", 404, "erro", e.getMessage()));
    }

    @ExceptionHandler(AcaoNegadaException.class)
    public ResponseEntity<Map<String, Object>> negada(AcaoNegadaException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("status", 403, "erro", e.getMessage()));
    }

    @ExceptionHandler(PropostaJaDecididaException.class)
    public ResponseEntity<Map<String, Object>> jaDecidida(PropostaJaDecididaException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("status", 409, "erro", e.getMessage()));
    }

    @ExceptionHandler(PerguntaInvalidaException.class)
    public ResponseEntity<Map<String, Object>> invalida(PerguntaInvalidaException e) {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "erro", e.getMessage()));
    }
}
