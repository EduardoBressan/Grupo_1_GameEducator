package br.edu.facens.agent.agente;

import java.time.Instant;

// RNF03: o que fica registrado. 'usuario' ja vem mascarado; 'detalhe' nunca carrega dado pessoal.
public record EventoDeAuditoria(Instant quando, String usuario, String papel, String acao, String detalhe, boolean permitido) {
}
