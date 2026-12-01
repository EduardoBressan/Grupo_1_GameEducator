package br.edu.facens.agent.agente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.facens.agent.seguranca.Sessao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// RF04/RNF03: o nucleo do agente com fakes. A regra central e: NADA e executado sem aprovacao explicita.
class AgenteServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T10:00:00Z");
    private static final Sessao ANA = new Sessao("ana@empresa.com", "COLABORADOR", 7L, "tk-ana");
    private static final Sessao BRUNO = new Sessao("bruno@empresa.com", "COLABORADOR", 8L, "tk-bruno");
    private static final Sessao ADMIN = new Sessao("admin@empresa.com", "ADMIN", null, "tk-admin");

    private final Map<String, PropostaDeAcao> guardadas = new LinkedHashMap<>();
    private final List<EventoDeAuditoria> eventos = new ArrayList<>();
    private final List<String> executadoNoCore = new ArrayList<>();
    private boolean coreFalha;
    private Instant relogioAtual = AGORA;

    // O planejador fake chama a ferramenta que o teste pedir, no lugar do modelo.
    private java.util.function.Function<Ferramentas, String> plano = f -> "nada a fazer";
    private AgenteService servico;

    @BeforeEach
    void preparar() {
        RepositorioDePropostas repositorio = new RepositorioDePropostas() {
            public void salvar(PropostaDeAcao p) {
                guardadas.put(p.getId(), p);
            }

            public Optional<PropostaDeAcao> buscar(String id) {
                return Optional.ofNullable(guardadas.get(id));
            }

            public List<PropostaDeAcao> doUsuario(String email) {
                return guardadas.values().stream()
                        .filter(p -> p.getEmailDoUsuario().equals(email))
                        .sorted(Comparator.comparing(PropostaDeAcao::getCriadaEm).reversed())
                        .toList();
            }
        };
        AuditoriaPort auditoria = new AuditoriaPort() {
            public void registrar(EventoDeAuditoria e) {
                eventos.add(e);
            }

            public List<EventoDeAuditoria> ultimos(int quantidade) {
                return eventos.reversed().stream().limit(quantidade).toList();
            }
        };
        ConsultasNoCorePort consultas = new ConsultasNoCorePort() {
            public List<CursoDoCatalogo> cursos(String token) {
                return List.of(new CursoDoCatalogo(2L, "DevOps Essencial", "Programacao"));
            }

            public List<MatriculaDoAluno> matriculas(Long alunoId, String token) {
                return List.of(new MatriculaDoAluno(1L, "Estruturas de Dados", "CONCLUIDO", 9.0));
            }
        };
        AcoesNoCorePort acoes = new AcoesNoCorePort() {
            public String matricular(Long alunoId, Long cursoId, String token) {
                if (coreFalha) {
                    throw new AcaoNoCoreFalhouException("O Core recusou a acao para o seu usuario (HTTP 403).");
                }
                executadoNoCore.add("matricular:" + alunoId + ":" + cursoId + ":" + token);
                return "Matricula criada em DevOps Essencial (numero 10).";
            }

            public String solicitarTreinamento(String token) {
                executadoNoCore.add("treinar:" + token);
                return "Treinamento solicitado (pedido abc, status PENDENTE).";
            }
        };
        PlanejadorPort planejador = new PlanejadorPort() {
            public String planejar(String sistema, String pergunta, Ferramentas ferramentas) {
                return plano.apply(ferramentas);
            }

            public String modo() {
                return "fake";
            }
        };
        Clock relogio = new Clock() {
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            public Clock withZone(ZoneId zone) {
                return this;
            }

            public Instant instant() {
                return relogioAtual;
            }
        };
        servico = new AgenteService(planejador, consultas, acoes, repositorio, auditoria, relogio);
    }

    private PropostaDeAcao proporMatricula(Sessao sessao) {
        plano = f -> f.proporMatricula(2L);
        return servico.conversar(sessao, "quero me matricular no curso 2").propostas().get(0);
    }

    @Test
    @DisplayName("RF04: a ferramenta de acao APENAS propoe; nada e executado no Core")
    void proporNaoExecuta() {
        RespostaDoAgente resposta = servico.conversar(ANA, "quero me matricular no curso 2");
        plano = f -> f.proporMatricula(2L);
        resposta = servico.conversar(ANA, "quero me matricular no curso 2");

        assertEquals(1, resposta.propostas().size());
        PropostaDeAcao proposta = resposta.propostas().get(0);
        assertEquals(StatusDaProposta.AGUARDANDO_AUTORIZACAO, proposta.getStatus());
        assertEquals(TipoDeAcao.MATRICULAR_EM_CURSO, proposta.getTipo());
        assertTrue(proposta.getDescricao().contains("DevOps Essencial"));
        assertTrue(executadoNoCore.isEmpty(), "nada pode ser executado sem aprovacao");
        assertTrue(resposta.texto().contains("PENDENTE DE AUTORIZACAO"));
    }

    @Test
    @DisplayName("RF04: so depois do aprovar() a acao acontece, e com o token do usuario")
    void aprovarExecutaComOTokenDoUsuario() {
        PropostaDeAcao proposta = proporMatricula(ANA);

        PropostaDeAcao decidida = servico.aprovar(ANA, proposta.getId());

        assertEquals(StatusDaProposta.APROVADA_E_EXECUTADA, decidida.getStatus());
        assertEquals(List.of("matricular:7:2:tk-ana"), executadoNoCore);
        assertTrue(decidida.getResultado().contains("Matricula criada"));
    }

    @Test
    @DisplayName("RF04: recusar nao executa nada")
    void recusarNaoExecuta() {
        PropostaDeAcao proposta = proporMatricula(ANA);

        PropostaDeAcao decidida = servico.recusar(ANA, proposta.getId());

        assertEquals(StatusDaProposta.RECUSADA, decidida.getStatus());
        assertTrue(executadoNoCore.isEmpty());
        assertTrue(decidida.getResultado().contains("nada foi executado"));
    }

    @Test
    @DisplayName("Aprovar duas vezes nao executa duas vezes (409 na segunda)")
    void aprovarEIdempotente() {
        PropostaDeAcao proposta = proporMatricula(ANA);
        servico.aprovar(ANA, proposta.getId());

        assertThrows(PropostaJaDecididaException.class, () -> servico.aprovar(ANA, proposta.getId()));
        assertThrows(PropostaJaDecididaException.class, () -> servico.recusar(ANA, proposta.getId()));
        assertEquals(1, executadoNoCore.size());
    }

    @Test
    @DisplayName("RNF03: outro usuario nao aprova, nao recusa e nem descobre a proposta alheia")
    void propostaEhDoDono() {
        PropostaDeAcao daAna = proporMatricula(ANA);

        assertThrows(PropostaNaoEncontradaException.class, () -> servico.aprovar(BRUNO, daAna.getId()));
        assertThrows(PropostaNaoEncontradaException.class, () -> servico.recusar(BRUNO, daAna.getId()));
        assertTrue(servico.propostasDe(BRUNO).isEmpty());
        assertEquals(1, servico.propostasDe(ANA).size());
        assertTrue(executadoNoCore.isEmpty());
    }

    @Test
    @DisplayName("Proposta expirada (10 min) nao executa; o usuario precisa pedir de novo")
    void propostaExpira() {
        PropostaDeAcao proposta = proporMatricula(ANA);
        relogioAtual = AGORA.plusSeconds(601);

        PropostaDeAcao decidida = servico.aprovar(ANA, proposta.getId());

        assertEquals(StatusDaProposta.EXPIRADA, decidida.getStatus());
        assertTrue(executadoNoCore.isEmpty());
    }

    @Test
    @DisplayName("RNF03: colaborador nao consegue propor treinamento do modelo")
    void treinamentoSoAdmin() {
        plano = f -> f.proporTreinamentoDoModelo();

        RespostaDoAgente respostaDoColaborador = servico.conversar(ANA, "treinar o modelo agora");

        assertTrue(respostaDoColaborador.propostas().isEmpty());
        assertTrue(respostaDoColaborador.texto().contains("Somente administradores"));
        assertTrue(eventos.stream().anyMatch(e -> !e.permitido() && e.acao().contains("TREINAMENTO")));

        RespostaDoAgente respostaDoAdmin = servico.conversar(ADMIN, "treinar o modelo agora");
        assertEquals(1, respostaDoAdmin.propostas().size());
        servico.aprovar(ADMIN, respostaDoAdmin.propostas().get(0).getId());
        assertEquals(List.of("treinar:tk-admin"), executadoNoCore);
    }

    @Test
    @DisplayName("RNF03: as ferramentas usam o aluno do token; nao existe parametro de identidade")
    void ferramentasUsamOAlunoDoToken() {
        plano = Ferramentas::minhasMatriculas;

        assertTrue(servico.conversar(ANA, "quais sao minhas matriculas").texto().contains("Estruturas de Dados"));
        assertTrue(servico.conversar(ADMIN, "quais sao minhas matriculas").texto().contains("administrador"));

        for (java.lang.reflect.Method m : Ferramentas.class.getDeclaredMethods()) {
            for (Class<?> tipo : m.getParameterTypes()) {
                assertFalse(tipo.getSimpleName().contains("Sessao"), m.getName() + " nao deve receber identidade");
            }
        }
    }

    @Test
    @DisplayName("Falha do Core marca APROVADA_COM_FALHA e explica, sem derrubar o agente")
    void falhaNoCore() {
        PropostaDeAcao proposta = proporMatricula(ANA);
        coreFalha = true;

        PropostaDeAcao decidida = servico.aprovar(ANA, proposta.getId());

        assertEquals(StatusDaProposta.APROVADA_COM_FALHA, decidida.getStatus());
        assertTrue(decidida.getResultado().contains("HTTP 403"));
    }

    @Test
    @DisplayName("Planejador fora do ar nao derruba o agente nem cria proposta")
    void planejadorForaDoAr() {
        plano = f -> {
            throw new IllegalStateException("modelo fora");
        };

        RespostaDoAgente resposta = servico.conversar(ANA, "quais cursos existem");

        assertTrue(resposta.texto().contains("indisponivel"));
        assertTrue(resposta.propostas().isEmpty());
    }

    @Test
    @DisplayName("RNF03: a auditoria registra tudo com e-mail mascarado e e so para ADMIN")
    void auditoriaMascaradaESoAdmin() {
        proporMatricula(ANA);

        assertThrows(AcaoNegadaException.class, () -> servico.auditoria(ANA, 10));
        List<EventoDeAuditoria> log = servico.auditoria(ADMIN, 50);

        assertFalse(log.isEmpty());
        assertTrue(eventos.stream().noneMatch(e -> e.usuario().contains("ana@")), "e-mail nao pode ir cru para o log");
        assertTrue(eventos.stream().anyMatch(e -> e.usuario().equals("a**@empresa.com")));
        assertTrue(eventos.stream().anyMatch(e -> e.acao().equals("proposta:MATRICULAR_EM_CURSO")));
        assertTrue(eventos.stream().noneMatch(e -> e.detalhe().contains("matricular no curso 2")),
                "o texto do usuario vai mascarado, nao inteiro");
    }

    @Test
    @DisplayName("Pergunta vazia ou curta e recusada; muito longa e cortada")
    void validaAPergunta() {
        assertThrows(PerguntaInvalidaException.class, () -> servico.conversar(ANA, null));
        assertThrows(PerguntaInvalidaException.class, () -> servico.conversar(ANA, "  "));
        assertThrows(PerguntaInvalidaException.class, () -> servico.conversar(ANA, "oi"));

        plano = f -> "ok";
        assertEquals("ok", servico.conversar(ANA, "x".repeat(2000)).texto());
    }

    @Test
    @DisplayName("Admin sem cadastro de colaborador nao consegue propor matricula para si")
    void adminNaoTemMatriculaPropria() {
        plano = f -> f.proporMatricula(2L);

        RespostaDoAgente resposta = servico.conversar(ADMIN, "me matricula no curso 2");

        assertTrue(resposta.propostas().isEmpty());
        assertTrue(resposta.texto().contains("nao tem cadastro de colaborador"));
    }

    @Test
    @DisplayName("Id de curso invalido nao gera proposta")
    void cursoInvalido() {
        plano = f -> f.proporMatricula(0L);

        assertTrue(servico.conversar(ANA, "me matricula no curso zero").propostas().isEmpty());
    }
}
