package br.edu.facens.agent.agente;

import br.edu.facens.agent.seguranca.Sessao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

// RF04/RNF03: caso de uso do agente. Regras que NAO dependem do modelo:
//  - toda acao passa por proposta + autorizacao explicita do usuario;
//  - a proposta so pode ser decidida pelo dono, uma unica vez, e expira em 10 minutos;
//  - a execucao usa o token do usuario (o Core reavalia a permissao);
//  - tudo entra no log de auditoria com o e-mail mascarado.
@Service
class AgenteService implements AgenteApi {

    private static final Logger LOG = LoggerFactory.getLogger(AgenteService.class);
    static final int TAMANHO_MAXIMO_PERGUNTA = 500;

    private final PlanejadorPort planejador;
    private final ConsultasNoCorePort consultas;
    private final AcoesNoCorePort acoes;
    private final RepositorioDePropostas propostas;
    private final AuditoriaPort auditoria;
    private final Clock relogio;

    AgenteService(PlanejadorPort planejador, ConsultasNoCorePort consultas, AcoesNoCorePort acoes,
                  RepositorioDePropostas propostas, AuditoriaPort auditoria, Clock relogio) {
        this.planejador = planejador;
        this.consultas = consultas;
        this.acoes = acoes;
        this.propostas = propostas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Override
    public RespostaDoAgente conversar(Sessao sessao, String pergunta) {
        String texto = validar(pergunta);
        registrar(sessao, "conversar", Mascara.tamanhoDeTexto(texto), true);

        FerramentasDaSessao ferramentas = new FerramentasDaSessao(sessao, consultas, propostas, auditoria, relogio);
        String resposta;
        try {
            resposta = planejador.planejar(
                    PromptAgente.instrucaoDoSistema(sessao.papel(), sessao.alunoId()),
                    PromptAgente.pergunta(texto),
                    ferramentas);
        } catch (RuntimeException e) {
            LOG.warn("Planejador do agente indisponivel: {}", e.getMessage());
            registrar(sessao, "conversar:falha", "planejador indisponivel", false);
            resposta = "O assistente esta indisponivel no momento. As demais funcoes continuam funcionando.";
        }
        return new RespostaDoAgente(resposta, ferramentas.criadasAgora(), planejador.modo());
    }

    @Override
    public List<PropostaDeAcao> propostasDe(Sessao sessao) {
        return propostas.doUsuario(sessao.email());
    }

    @Override
    public PropostaDeAcao aprovar(Sessao sessao, String propostaId) {
        PropostaDeAcao proposta = minhaProposta(sessao, propostaId);
        if (proposta.expirada(Instant.now(relogio))) {
            proposta.marcar(StatusDaProposta.EXPIRADA, "A autorizacao expirou; peca a acao novamente.");
            propostas.salvar(proposta);
            registrar(sessao, "aprovar:" + proposta.getTipo(), "expirada " + propostaId, false);
            return proposta;
        }

        try {
            String resultado = executar(proposta, sessao);
            proposta.marcar(StatusDaProposta.APROVADA_E_EXECUTADA, resultado);
            registrar(sessao, "executar:" + proposta.getTipo(), "ok " + propostaId, true);
        } catch (AcaoNoCoreFalhouException e) {
            proposta.marcar(StatusDaProposta.APROVADA_COM_FALHA, "Nao foi possivel executar: " + e.getMessage());
            registrar(sessao, "executar:" + proposta.getTipo(), "falhou " + propostaId, false);
        }
        propostas.salvar(proposta);
        return proposta;
    }

    @Override
    public PropostaDeAcao recusar(Sessao sessao, String propostaId) {
        PropostaDeAcao proposta = minhaProposta(sessao, propostaId);
        proposta.marcar(StatusDaProposta.RECUSADA, "Acao recusada pelo usuario; nada foi executado.");
        propostas.salvar(proposta);
        registrar(sessao, "recusar:" + proposta.getTipo(), propostaId, true);
        return proposta;
    }

    @Override
    public List<EventoDeAuditoria> auditoria(Sessao sessao, int quantidade) {
        if (!sessao.ehAdmin()) {
            registrar(sessao, "auditoria", "negada: papel COLABORADOR", false);
            throw new AcaoNegadaException("Somente administradores veem o log de auditoria.");
        }
        registrar(sessao, "auditoria", "consulta", true);
        return auditoria.ultimos(quantidade);
    }

    private String executar(PropostaDeAcao proposta, Sessao sessao) {
        return switch (proposta.getTipo()) {
            case MATRICULAR_EM_CURSO -> acoes.matricular(proposta.getAlunoId(),
                    ((Number) proposta.getParametros().get("cursoId")).longValue(), sessao.token());
            case SOLICITAR_TREINAMENTO_DO_MODELO -> {
                if (!sessao.ehAdmin()) {
                    // Defesa extra: o papel e reconferido na hora de executar, nao so ao propor.
                    throw new AcaoNoCoreFalhouException("Somente administradores podem treinar o modelo.");
                }
                yield acoes.solicitarTreinamento(sessao.token());
            }
        };
    }

    // RNF03: so o dono decide a propria proposta. Para quem nao e dono, a resposta e a mesma de "nao existe":
    // ninguem descobre se um id pertence a outra pessoa.
    private PropostaDeAcao minhaProposta(Sessao sessao, String id) {
        PropostaDeAcao proposta = propostas.buscar(id)
                .filter(p -> p.getEmailDoUsuario().equals(sessao.email()))
                .orElseThrow(() -> {
                    registrar(sessao, "decidir", "proposta inacessivel", false);
                    return new PropostaNaoEncontradaException(id);
                });
        if (proposta.getStatus().terminal()) {
            throw new PropostaJaDecididaException(id, proposta.getStatus());
        }
        return proposta;
    }

    private String validar(String pergunta) {
        String limpo = pergunta == null ? "" : pergunta.replaceAll("\\s+", " ").trim();
        if (limpo.length() < 3) {
            throw new PerguntaInvalidaException("Escreva sua pergunta (minimo 3 caracteres).");
        }
        return limpo.length() > TAMANHO_MAXIMO_PERGUNTA ? limpo.substring(0, TAMANHO_MAXIMO_PERGUNTA) : limpo;
    }

    private void registrar(Sessao sessao, String acao, String detalhe, boolean permitido) {
        auditoria.registrar(new EventoDeAuditoria(Instant.now(relogio), Mascara.email(sessao.email()),
                sessao.papel(), acao, detalhe, permitido));
    }
}
