package br.edu.facens.agent.agente.adapter.http;

import br.edu.facens.agent.agente.AuditoriaPort;
import br.edu.facens.agent.agente.EventoDeAuditoria;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// RNF03: grava no log da aplicacao (fica em docker compose logs) e mantem os ultimos eventos em memoria
// para a tela de auditoria. O e-mail ja chega mascarado do dominio.
@Component
public class AuditoriaEmMemoriaELog implements AuditoriaPort {

    private static final Logger LOG = LoggerFactory.getLogger("auditoria");
    private static final int MEMORIA = 200;

    private final Deque<EventoDeAuditoria> ultimos = new ArrayDeque<>();

    @Override
    public synchronized void registrar(EventoDeAuditoria evento) {
        LOG.info("{} papel={} acao={} detalhe={} permitido={}",
                evento.usuario(), evento.papel(), evento.acao(), evento.detalhe(), evento.permitido());
        ultimos.addFirst(evento);
        while (ultimos.size() > MEMORIA) {
            ultimos.removeLast();
        }
    }

    @Override
    public synchronized List<EventoDeAuditoria> ultimos(int quantidade) {
        return new ArrayList<>(ultimos.stream().limit(Math.max(1, quantidade)).toList());
    }
}
