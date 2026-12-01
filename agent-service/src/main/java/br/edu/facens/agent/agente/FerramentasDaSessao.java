package br.edu.facens.agent.agente;

import br.edu.facens.agent.seguranca.Sessao;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// RF04/RNF03: as ferramentas SEMPRE agem no escopo da sessao que as criou.
// Mesmo que o modelo tente passar outro aluno, nao existe parametro de aluno: o id vem do token.
// As ferramentas de acao nao executam nada; apenas registram uma proposta para o usuario autorizar.
class FerramentasDaSessao implements Ferramentas {

    private final Sessao sessao;
    private final ConsultasNoCorePort consultas;
    private final RepositorioDePropostas propostas;
    private final AuditoriaPort auditoria;
    private final Clock relogio;
    private final List<PropostaDeAcao> criadasAgora = new ArrayList<>();

    FerramentasDaSessao(Sessao sessao, ConsultasNoCorePort consultas, RepositorioDePropostas propostas,
                        AuditoriaPort auditoria, Clock relogio) {
        this.sessao = sessao;
        this.consultas = consultas;
        this.propostas = propostas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    List<PropostaDeAcao> criadasAgora() {
        return List.copyOf(criadasAgora);
    }

    @Override
    public String listarCursos() {
        registrar("ferramenta:listarCursos", "catalogo", true);
        List<ConsultasNoCorePort.CursoDoCatalogo> cursos;
        try {
            cursos = consultas.cursos(sessao.token());
        } catch (RuntimeException e) {
            return "Nao foi possivel consultar o catalogo agora.";
        }
        if (cursos.isEmpty()) {
            return "O catalogo esta vazio.";
        }
        return "Cursos do catalogo:\n" + cursos.stream()
                .map(c -> "- id " + c.id() + ": " + c.titulo() + " (" + c.area() + ")")
                .collect(Collectors.joining("\n"));
    }

    @Override
    public String minhasMatriculas() {
        if (sessao.alunoId() == null) {
            registrar("ferramenta:minhasMatriculas", "sem colaborador vinculado", false);
            return "Este usuario e administrador e nao tem matriculas proprias.";
        }
        registrar("ferramenta:minhasMatriculas", "aluno " + sessao.alunoId(), true);
        List<ConsultasNoCorePort.MatriculaDoAluno> matriculas;
        try {
            matriculas = consultas.matriculas(sessao.alunoId(), sessao.token());
        } catch (RuntimeException e) {
            return "Nao foi possivel consultar as matriculas agora.";
        }
        if (matriculas.isEmpty()) {
            return "Voce ainda nao tem matriculas.";
        }
        return "Suas matriculas:\n" + matriculas.stream()
                .map(m -> "- " + m.cursoTitulo() + ": " + m.status()
                        + (m.mediaFinal() != null ? " (media " + m.mediaFinal() + ")" : ""))
                .collect(Collectors.joining("\n"));
    }

    @Override
    public String proporMatricula(Long cursoId) {
        if (cursoId == null || cursoId <= 0) {
            return "Informe o id do curso (use a ferramenta de catalogo para descobrir).";
        }
        if (sessao.alunoId() == null) {
            registrar("proposta:MATRICULAR_EM_CURSO", "negada: admin sem cadastro de colaborador", false);
            return "Administrador nao tem cadastro de colaborador para matricular.";
        }
        String titulo = tituloDoCurso(cursoId);
        PropostaDeAcao proposta = new PropostaDeAcao(sessao.email(), sessao.alunoId(),
                TipoDeAcao.MATRICULAR_EM_CURSO, Map.of("cursoId", cursoId),
                "Matricular voce no curso " + titulo + " (id " + cursoId + ")", Instant.now(relogio));
        return registrarProposta(proposta);
    }

    @Override
    public String proporTreinamentoDoModelo() {
        if (!sessao.ehAdmin()) {
            registrar("proposta:SOLICITAR_TREINAMENTO_DO_MODELO", "negada: papel COLABORADOR", false);
            return "Somente administradores podem solicitar o treinamento do modelo.";
        }
        PropostaDeAcao proposta = new PropostaDeAcao(sessao.email(), sessao.alunoId(),
                TipoDeAcao.SOLICITAR_TREINAMENTO_DO_MODELO, Map.of(),
                "Solicitar um novo treinamento do modelo de classificacao", Instant.now(relogio));
        return registrarProposta(proposta);
    }

    private String registrarProposta(PropostaDeAcao proposta) {
        propostas.salvar(proposta);
        criadasAgora.add(proposta);
        registrar("proposta:" + proposta.getTipo(), "criada " + proposta.getId(), true);
        return "ACAO PENDENTE DE AUTORIZACAO (nao executada): " + proposta.getDescricao()
                + ". Avise o usuario que ele precisa aprovar para que a acao aconteca.";
    }

    private String tituloDoCurso(Long cursoId) {
        try {
            return consultas.cursos(sessao.token()).stream()
                    .filter(c -> cursoId.equals(c.id()))
                    .map(ConsultasNoCorePort.CursoDoCatalogo::titulo)
                    .findFirst()
                    .orElse("(curso " + cursoId + ")");
        } catch (RuntimeException e) {
            return "(curso " + cursoId + ")";
        }
    }

    private void registrar(String acao, String detalhe, boolean permitido) {
        auditoria.registrar(new EventoDeAuditoria(Instant.now(relogio), Mascara.email(sessao.email()),
                sessao.papel(), acao, detalhe, permitido));
    }

    // Deixa explicito no codigo que nenhum parametro de identidade vem do modelo.
    Map<String, Object> escopo() {
        Map<String, Object> escopo = new LinkedHashMap<>();
        escopo.put("papel", sessao.papel());
        escopo.put("alunoId", sessao.alunoId());
        return escopo;
    }
}
