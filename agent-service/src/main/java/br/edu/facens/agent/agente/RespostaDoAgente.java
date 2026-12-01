package br.edu.facens.agent.agente;

import java.util.List;

// RF04: o que o front recebe. 'propostas' sao as acoes que o agente quer executar e que aguardam o "sim".
public record RespostaDoAgente(String texto, List<PropostaDeAcao> propostas, String modo) {
}
