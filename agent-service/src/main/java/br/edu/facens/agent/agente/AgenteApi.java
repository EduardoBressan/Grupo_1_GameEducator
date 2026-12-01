package br.edu.facens.agent.agente;

import br.edu.facens.agent.seguranca.Sessao;

import java.util.List;

// RF04/RNF03: porta de entrada do modulo Agente.
public interface AgenteApi {

    RespostaDoAgente conversar(Sessao sessao, String pergunta);

    List<PropostaDeAcao> propostasDe(Sessao sessao);

    // Executa a acao APROVADA pelo usuario, no Core, com o token dele.
    PropostaDeAcao aprovar(Sessao sessao, String propostaId);

    PropostaDeAcao recusar(Sessao sessao, String propostaId);

    List<EventoDeAuditoria> auditoria(Sessao sessao, int quantidade);
}
