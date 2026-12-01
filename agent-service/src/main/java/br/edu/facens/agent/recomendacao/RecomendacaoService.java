package br.edu.facens.agent.recomendacao;

import br.edu.facens.agent.avaliacao.RegistroDeExecucoes;
import br.edu.facens.agent.seguranca.Sessao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

// RF03/RNF04/RNF05: caso de uso, package-private como nos modulos do Core. Depende so das PORTAS:
// nao sabe que a busca e HTTP+Python nem que a geracao e Spring AI/OpenAI.
@Service
class RecomendacaoService implements RecomendacaoApi {

    private static final Logger LOG = LoggerFactory.getLogger(RecomendacaoService.class);
    static final int TRECHOS = 4;
    static final int TAMANHO_MAXIMO_OBJETIVO = 300;

    private final DocumentSearchPort busca;
    private final AiGenerationPort geracao;
    private final PerfilPort perfis;
    private final RegistroDeExecucoes execucoes;
    private final CacheDeRecomendacoes cache;
    private final Clock relogio;

    RecomendacaoService(DocumentSearchPort busca, AiGenerationPort geracao, PerfilPort perfis,
                        RegistroDeExecucoes execucoes, Clock relogio,
                        @Value("${cache.recomendacao-ttl-segundos:300}") long ttlSegundos) {
        this.busca = busca;
        this.geracao = geracao;
        this.perfis = perfis;
        this.execucoes = execucoes;
        this.relogio = relogio;
        this.cache = new CacheDeRecomendacoes(Duration.ofSeconds(ttlSegundos), relogio);
    }

    @Override
    public Recomendacao recomendar(Sessao sessao, Long alunoId, String objetivo) {
        Long alvo = alunoId != null ? alunoId : sessao.alunoId();
        if (alvo == null) {
            throw new PedidoInvalidoException("Informe o alunoId do colaborador.");
        }
        if (!sessao.podeVerAluno(alvo)) {
            throw new AcessoNegadoException("Voce so pode pedir recomendacoes para o seu proprio cadastro.");
        }
        String pedido = sanitizar(objetivo);

        String chave = alvo + "|" + pedido.toLowerCase(Locale.ROOT);
        Optional<Recomendacao> emCache = cache.buscar(chave);
        if (emCache.isPresent()) {
            return emCache.get();
        }

        List<Trecho> trechos;
        try {
            trechos = busca.buscar(pedido, TRECHOS);
        } catch (BuscaIndisponivelException e) {
            LOG.warn("Busca de documentos indisponivel (aluno {}): {}", alvo, e.getMessage());
            return resposta(alvo, Recomendacao.Origem.INDISPONIVEL,
                    "O servico de busca de documentos esta indisponivel no momento. Tente novamente em instantes; "
                            + "matricula e consulta continuam funcionando.", List.of(), false);
        }
        if (trechos.isEmpty()) {
            return resposta(alvo, Recomendacao.Origem.SEM_RESULTADOS,
                    "Nao encontrei informacoes nos documentos institucionais sobre esse objetivo.", List.of(), false);
        }

        Optional<PerfilDoColaborador> perfil = perfis.perfilDe(alvo, sessao.token());
        PedidoDeGeracao pedidoDeGeracao = new PedidoDeGeracao(
                PromptRecomendacao.INSTRUCAO_DO_SISTEMA,
                PromptRecomendacao.mensagemDoUsuario(pedido, trechos, perfil.orElse(null)),
                trechos);

        try {
            String texto = geracao.gerar(pedidoDeGeracao);
            Recomendacao pronta = resposta(alvo, Recomendacao.Origem.RAG_LLM, texto, trechos, perfil.isPresent());
            cache.guardar(chave, pronta);
            registrarParaAvaliacao(sessao, alvo, pedido, pronta);
            return pronta;
        } catch (GeracaoIndisponivelException e) {
            LOG.warn("Gerador de texto indisponivel; devolvendo so os trechos (aluno {}): {}", alvo, e.getMessage());
            Recomendacao semLlm = resposta(alvo, Recomendacao.Origem.RAG_SEM_LLM, resumoDosTrechos(trechos),
                    trechos, perfil.isPresent());
            registrarParaAvaliacao(sessao, alvo, pedido, semLlm);
            return semLlm;
        }
    }

    // RF06: guarda a evidencia da execucao (pergunta, trechos recuperados e resposta) para o RAGAS medir depois.
    // So o que teve documento recuperado entra; resposta em cache nao e registrada de novo.
    // O registro nunca pode quebrar a recomendacao: falha aqui vira aviso, nao erro para o usuario.
    private void registrarParaAvaliacao(Sessao sessao, Long alunoId, String pergunta, Recomendacao recomendacao) {
        try {
            List<String> contextos = recomendacao.fontes().stream()
                    .map(t -> "[" + t.documento() + " / " + t.secao() + "] " + t.texto())
                    .toList();
            execucoes.registrar(sessao.email(), alunoId, pergunta, contextos, recomendacao.texto(),
                    recomendacao.origem().name());
        } catch (RuntimeException e) {
            LOG.warn("Nao foi possivel registrar a execucao do RAG para avaliacao (aluno {}): {}",
                    alunoId, e.getMessage());
        }
    }

    // Normaliza espacos e caracteres de controle, remove delimitadores do prompt e limita o tamanho.
    static String sanitizar(String objetivo) {
        String limpo = objetivo == null ? "" : PromptRecomendacao.neutralizar(objetivo)
                .replaceAll("\\p{Cntrl}", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (limpo.length() < 3) {
            throw new PedidoInvalidoException("Descreva seu objetivo de aprendizado (minimo 3 caracteres).");
        }
        return limpo.length() > TAMANHO_MAXIMO_OBJETIVO ? limpo.substring(0, TAMANHO_MAXIMO_OBJETIVO) : limpo;
    }

    private Recomendacao resposta(Long alunoId, Recomendacao.Origem origem, String texto, List<Trecho> fontes,
                                  boolean perfilConsiderado) {
        return new Recomendacao(alunoId, origem, texto, fontes, perfilConsiderado, geracao.modo(), false, Instant.now(relogio));
    }

    private static String resumoDosTrechos(List<Trecho> trechos) {
        return "O assistente de texto esta indisponivel; seguem os trechos mais relevantes dos documentos:\n"
                + trechos.stream()
                .map(t -> "- [" + t.documento() + " / " + t.secao() + "] " + resumir(t.texto()))
                .collect(Collectors.joining("\n"));
    }

    private static String resumir(String texto) {
        String linha = texto.replaceAll("\\s+", " ").trim();
        return linha.length() > 220 ? linha.substring(0, 220) + "..." : linha;
    }
}
