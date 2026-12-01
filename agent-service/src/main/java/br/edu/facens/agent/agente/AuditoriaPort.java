package br.edu.facens.agent.agente;

import java.util.List;

// RNF03: porta de saida do log de auditoria do agente.
public interface AuditoriaPort {

    void registrar(EventoDeAuditoria evento);

    // Ultimos eventos (para a tela de auditoria e para a demonstracao no video).
    List<EventoDeAuditoria> ultimos(int quantidade);
}
