package br.edu.facens.agent.avaliacao.adapter.http;

import br.edu.facens.agent.avaliacao.ExecucaoRag;
import br.edu.facens.agent.avaliacao.RegistroDeExecucoes;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Guarda as execucoes do RAG em memoria, como as propostas do agente (mesma limitacao declarada:
// reiniciar o agent-service perde o historico, e nada executado se perde com isso).
//
// Nao vai para banco de proposito: a execucao guarda a pergunta e a resposta do colaborador, e
// manter isso so em memoria, com prazo de vida curto, e o tratamento mais conservador (RNF03).
@Component
public class RegistroDeExecucoesEmMemoria implements RegistroDeExecucoes {

    public static final int LIMITE = 200;

    private final Map<String, ExecucaoRag> execucoes = new ConcurrentHashMap<>();
    private final Map<String, String> avaliacoes = new ConcurrentHashMap<>();
    private final Clock relogio;

    public RegistroDeExecucoesEmMemoria(Clock relogio) {
        this.relogio = relogio;
    }

    @Override
    public ExecucaoRag registrar(String emailDoUsuario, Long alunoId, String pergunta, List<String> contextos,
                                 String resposta, String origem) {
        descartarAntigas();
        ExecucaoRag execucao = new ExecucaoRag(UUID.randomUUID().toString(), emailDoUsuario, alunoId,
                pergunta, contextos, resposta, origem, Instant.now(relogio));
        execucoes.put(execucao.id(), execucao);
        return execucao;
    }

    @Override
    public Optional<ExecucaoRag> buscar(String execucaoId) {
        return execucaoId == null ? Optional.empty() : Optional.ofNullable(execucoes.get(execucaoId));
    }

    @Override
    public List<ExecucaoRag> doUsuario(String emailDoUsuario) {
        return ordenadas(execucoes.values().stream()
                .filter(e -> e.emailDoUsuario().equals(emailDoUsuario))
                .toList());
    }

    @Override
    public List<ExecucaoRag> todas() {
        return ordenadas(execucoes.values());
    }

    @Override
    public void vincularAvaliacao(String avaliacaoId, String execucaoId) {
        avaliacoes.put(avaliacaoId, execucaoId);
    }

    @Override
    public Optional<ExecucaoRag> execucaoDaAvaliacao(String avaliacaoId) {
        return avaliacaoId == null ? Optional.empty() : buscar(avaliacoes.get(avaliacaoId));
    }

    // Mantem o historico curto: descarta as mais antigas ao chegar no limite.
    private void descartarAntigas() {
        if (execucoes.size() < LIMITE) {
            return;
        }
        execucoes.values().stream()
                .sorted(Comparator.comparing(ExecucaoRag::criadaEm))
                .limit(Math.max(1, LIMITE / 2L))
                .map(ExecucaoRag::id)
                .forEach(id -> {
                    execucoes.remove(id);
                    avaliacoes.values().removeIf(id::equals);
                });
    }

    private static List<ExecucaoRag> ordenadas(Iterable<ExecucaoRag> origem) {
        List<ExecucaoRag> lista = new ArrayList<>();
        origem.forEach(lista::add);
        lista.sort(Comparator.comparing(ExecucaoRag::criadaEm).reversed());
        return lista;
    }
}
