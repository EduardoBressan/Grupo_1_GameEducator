package br.edu.facens.agent.avaliacao;

import br.edu.facens.agent.seguranca.Sessao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

// Avaliacao da qualidade do RAG (RAGAS). Depende so das PORTAS: nao sabe que o avaliador e
// um FastAPI nem que o registro das execucoes esta em memoria.
//
// Regra de dono (RNF03): a pergunta e a resposta do colaborador sao dados dele. O colaborador
// so lista, avalia e consulta o que e seu; o ADMIN enxerga tudo. Execucao de outro usuario
// responde 404, e nao 403, para nao confirmar que ela existe.
@Service
class AvaliacaoService implements AvaliacaoApi {

    private static final Logger LOG = LoggerFactory.getLogger(AvaliacaoService.class);
    static final int TAMANHO_MAXIMO_REFERENCIA = 2000;

    private final RegistroDeExecucoes registro;
    private final AvaliadorRagPort avaliador;

    AvaliacaoService(RegistroDeExecucoes registro, AvaliadorRagPort avaliador) {
        this.registro = registro;
        this.avaliador = avaliador;
    }

    @Override
    public List<ExecucaoRag> execucoes(Sessao sessao) {
        return sessao.ehAdmin() ? registro.todas() : registro.doUsuario(sessao.email());
    }

    @Override
    public String avaliar(Sessao sessao, String execucaoId, String referencia) {
        ExecucaoRag execucao = minhaExecucao(sessao, registro.buscar(execucaoId));
        if (!execucao.avaliavel()) {
            throw new AvaliacaoInvalidaException(
                    "Essa execucao nao recuperou documentos, entao nao ha o que o RAGAS medir.");
        }

        String limpa = limparReferencia(referencia);
        String avaliacaoId = avaliador.iniciar(execucao, limpa);
        registro.vincularAvaliacao(avaliacaoId, execucao.id());

        // Sem a pergunta e sem a resposta no log (RNF03): so o que permite auditar o fluxo.
        LOG.info("Avaliacao RAGAS iniciada: avaliacao={} execucao={} comReferencia={}",
                avaliacaoId, execucao.id(), !limpa.isEmpty());
        return avaliacaoId;
    }

    @Override
    public ResultadoDaAvaliacao consultar(Sessao sessao, String avaliacaoId) {
        minhaExecucao(sessao, registro.execucaoDaAvaliacao(avaliacaoId));
        return avaliador.consultar(avaliacaoId);
    }

    private ExecucaoRag minhaExecucao(Sessao sessao, Optional<ExecucaoRag> encontrada) {
        ExecucaoRag execucao = encontrada.orElseThrow(
                () -> new ExecucaoNaoEncontradaException("Execucao do RAG nao encontrada."));
        if (!sessao.ehAdmin() && !execucao.emailDoUsuario().equals(sessao.email())) {
            throw new ExecucaoNaoEncontradaException("Execucao do RAG nao encontrada.");
        }
        return execucao;
    }

    static String limparReferencia(String referencia) {
        if (referencia == null) {
            return "";
        }
        String limpa = referencia.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        if (limpa.length() > TAMANHO_MAXIMO_REFERENCIA) {
            throw new AvaliacaoInvalidaException(
                    "A resposta de referencia deve ter ate " + TAMANHO_MAXIMO_REFERENCIA + " caracteres.");
        }
        return limpa;
    }
}
