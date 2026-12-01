package br.edu.facens.agent.agente.adapter.web;

import br.edu.facens.agent.agente.EventoDeAuditoria;
import br.edu.facens.agent.agente.PropostaDeAcao;
import br.edu.facens.agent.agente.RespostaDoAgente;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// Camada web do agente: mapeamento manual, no padrao do projeto.
final class AgenteDTOs {

    private AgenteDTOs() {
    }

    record PerguntaDTO(String pergunta) {
    }

    record RespostaDTO(String texto, String modo, List<PropostaDTO> propostas) {
    }

    record PropostaDTO(String id, String tipo, String status, String descricao, Map<String, Object> parametros,
                       Instant criadaEm, Instant expiraEm, boolean aguardandoAutorizacao, String resultado) {
    }

    record EventoDTO(Instant quando, String usuario, String papel, String acao, String detalhe, boolean permitido) {
    }

    static RespostaDTO de(RespostaDoAgente resposta) {
        return new RespostaDTO(resposta.texto(), resposta.modo(), resposta.propostas().stream().map(AgenteDTOs::de).toList());
    }

    static PropostaDTO de(PropostaDeAcao p) {
        return new PropostaDTO(p.getId(), p.getTipo().name(), p.getStatus().name(), p.getDescricao(),
                p.getParametros(), p.getCriadaEm(), p.getCriadaEm().plus(PropostaDeAcao.VALIDADE),
                !p.getStatus().terminal(), p.getResultado());
    }

    static EventoDTO de(EventoDeAuditoria e) {
        return new EventoDTO(e.quando(), e.usuario(), e.papel(), e.acao(), e.detalhe(), e.permitido());
    }
}
