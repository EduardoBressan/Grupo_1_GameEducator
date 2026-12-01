package br.edu.facens.agent.agente.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.agente.EventoDeAuditoria;
import br.edu.facens.agent.agente.PropostaDeAcao;
import br.edu.facens.agent.agente.StatusDaProposta;
import br.edu.facens.agent.agente.TipoDeAcao;
import br.edu.facens.agent.agente.adapter.http.AuditoriaEmMemoriaELog;
import br.edu.facens.agent.agente.adapter.http.RepositorioDePropostasEmMemoria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

// RF04/RNF03: adapters de armazenamento. Em memoria de proposito (limitacao declarada no README).
class RepositorioEAuditoriaTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    private final RepositorioDePropostasEmMemoria repositorio = new RepositorioDePropostasEmMemoria();
    private final AuditoriaEmMemoriaELog auditoria = new AuditoriaEmMemoriaELog();

    private PropostaDeAcao proposta(String email, Instant quando) {
        return new PropostaDeAcao(email, 7L, TipoDeAcao.MATRICULAR_EM_CURSO, Map.of("cursoId", 2L), "d", quando);
    }

    @Test
    @DisplayName("Guarda, busca por id e lista por usuario (mais recentes primeiro)")
    void guardaEBusca() {
        PropostaDeAcao antiga = proposta("ana@empresa.com", T0);
        PropostaDeAcao nova = proposta("ana@empresa.com", T0.plusSeconds(60));
        PropostaDeAcao deOutro = proposta("bruno@empresa.com", T0.plusSeconds(30));
        repositorio.salvar(antiga);
        repositorio.salvar(nova);
        repositorio.salvar(deOutro);

        assertEquals(antiga.getId(), repositorio.buscar(antiga.getId()).orElseThrow().getId());
        assertEquals(List.of(nova.getId(), antiga.getId()),
                repositorio.doUsuario("ana@empresa.com").stream().map(PropostaDeAcao::getId).toList());
        assertEquals(1, repositorio.doUsuario("bruno@empresa.com").size());
        assertTrue(repositorio.doUsuario("ninguem@empresa.com").isEmpty());
        assertTrue(repositorio.buscar("nao-existe").isEmpty());
        assertTrue(repositorio.buscar(null).isEmpty());
    }

    @Test
    @DisplayName("Salvar a mesma proposta de novo atualiza o status, nao duplica")
    void atualizaSemDuplicar() {
        PropostaDeAcao p = proposta("ana@empresa.com", T0);
        repositorio.salvar(p);
        p.marcar(StatusDaProposta.RECUSADA, "recusada");
        repositorio.salvar(p);

        assertEquals(1, repositorio.doUsuario("ana@empresa.com").size());
        assertEquals(StatusDaProposta.RECUSADA, repositorio.buscar(p.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("O armazenamento nao cresce sem limite e nunca descarta proposta pendente")
    void naoCresceSemLimite() {
        for (int i = 0; i < 1200; i++) {
            PropostaDeAcao p = proposta("ana@empresa.com", T0.plusSeconds(i));
            if (i % 2 == 0) {
                p.marcar(StatusDaProposta.RECUSADA, "x");
            }
            repositorio.salvar(p);
        }
        List<PropostaDeAcao> minhas = repositorio.doUsuario("ana@empresa.com");

        assertTrue(minhas.size() <= 1000, "guardou " + minhas.size());
        assertEquals(600, minhas.stream().filter(p -> !p.getStatus().terminal()).count());
    }

    @Test
    @DisplayName("A auditoria devolve os eventos mais recentes primeiro e limita a memoria")
    void auditoriaMantemOsUltimos() {
        for (int i = 0; i < 250; i++) {
            auditoria.registrar(new EventoDeAuditoria(T0.plusSeconds(i), "a**@x.com", "ADMIN", "acao" + i, "d", true));
        }

        List<EventoDeAuditoria> ultimos = auditoria.ultimos(5);

        assertEquals("acao249", ultimos.get(0).acao());
        assertEquals("acao245", ultimos.get(4).acao());
        assertEquals(200, auditoria.ultimos(1000).size());
        assertEquals(1, auditoria.ultimos(0).size());
    }
}
