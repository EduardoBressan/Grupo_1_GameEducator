package br.edu.facens.agent.recomendacao;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// RNF05: respostas geradas por LLM custam dinheiro. O mesmo pedido repetido dentro do TTL e atendido daqui.
// Em memoria e por instancia (limitacao declarada): suficiente para 1 replica; com varias, usar Redis.
final class CacheDeRecomendacoes {

    private static final int LIMITE = 500;

    private record Entrada(Recomendacao valor, Instant expiraEm) {
    }

    private final Map<String, Entrada> entradas = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock relogio;

    CacheDeRecomendacoes(Duration ttl, Clock relogio) {
        this.ttl = ttl;
        this.relogio = relogio;
    }

    Optional<Recomendacao> buscar(String chave) {
        Entrada entrada = entradas.get(chave);
        if (entrada == null) {
            return Optional.empty();
        }
        if (!entrada.expiraEm().isAfter(Instant.now(relogio))) {
            entradas.remove(chave);
            return Optional.empty();
        }
        return Optional.of(entrada.valor().comoCache());
    }

    void guardar(String chave, Recomendacao valor) {
        if (ttl.isZero() || ttl.isNegative()) {
            return;
        }
        if (entradas.size() >= LIMITE) {
            Instant agora = Instant.now(relogio);
            entradas.entrySet().removeIf(e -> !e.getValue().expiraEm().isAfter(agora));
            if (entradas.size() >= LIMITE) {
                entradas.clear(); // simples e seguro: melhor perder cache do que crescer sem limite
            }
        }
        entradas.put(chave, new Entrada(valor, Instant.now(relogio).plus(ttl)));
    }
}
