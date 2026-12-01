package com.example.grupo_1_gameeducator.treinamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// AF (RF05/RNF02): o caso de uso so com fakes das portas (sem Spring, banco nem RabbitMQ).
// O cenario central do RNF02 e "broker fora do ar": o pedido tem que ser ACEITO mesmo assim.
class TreinamentoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T10:00:00Z");

    private final Map<String, SolicitacaoTreinamento> banco = new LinkedHashMap<>();
    private final List<String> publicados = new ArrayList<>();
    private boolean brokerFora;
    private Instant relogioAtual = AGORA;
    private TreinamentoService servico;

    @BeforeEach
    void preparar() {
        RepositorioDeSolicitacoes repositorio = new RepositorioDeSolicitacoes() {
            public SolicitacaoTreinamento salvar(SolicitacaoTreinamento s) {
                banco.put(s.getId(), s);
                return s;
            }

            public void marcarPublicada(String id) {
                banco.get(id).marcarPublicada();
            }

            public Optional<SolicitacaoTreinamento> buscar(String id) {
                return Optional.ofNullable(banco.get(id));
            }

            public List<SolicitacaoTreinamento> listar() {
                return new ArrayList<>(banco.values());
            }

            public List<SolicitacaoTreinamento> naoPublicadasAte(Instant limite) {
                return banco.values().stream()
                        .filter(s -> !s.isPublicada() && s.getStatus() == StatusTreinamento.PENDENTE
                                && s.getCriadaEm().isBefore(limite))
                        .toList();
            }
        };
        PublicadorDePedidos publicador = s -> {
            if (brokerFora) {
                throw new PublicacaoIndisponivelException("broker fora");
            }
            publicados.add(s.getId());
        };
        Clock relogio = new Clock() {
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            public Instant instant() {
                return relogioAtual;
            }
        };
        servico = new TreinamentoService(repositorio, publicador, relogio);
    }

    @Test
    @DisplayName("Aceita o pedido, grava e publica (semente padrao 42)")
    void aceitaGravaEPublica() {
        SolicitacaoTreinamento s = servico.solicitar("admin@empresa.com", null, false);

        assertEquals(StatusTreinamento.PENDENTE, s.getStatus());
        assertEquals(42, s.getSemente());
        assertTrue(s.isPublicada());
        assertEquals(List.of(s.getId()), publicados);
        assertTrue(banco.containsKey(s.getId()));
    }

    @Test
    @DisplayName("RNF02: com o broker fora, o pedido e ACEITO e fica gravado como PENDENTE, sem erro")
    void aceitaMesmoComBrokerFora() {
        brokerFora = true;

        SolicitacaoTreinamento s = servico.solicitar("admin@empresa.com", 7, false);

        assertEquals(StatusTreinamento.PENDENTE, s.getStatus());
        assertFalse(s.isPublicada());
        assertTrue(banco.containsKey(s.getId()));
        assertTrue(publicados.isEmpty());
    }

    @Test
    @DisplayName("Quando o broker volta, o reenvio publica uma unica vez e nao repete")
    void reenviaQuandoBrokerVolta() {
        brokerFora = true;
        SolicitacaoTreinamento s = servico.solicitar("admin@empresa.com", null, false);
        relogioAtual = AGORA.plusSeconds(60);

        assertEquals(0, servico.reenviarPendentes(10)); // continua fora
        brokerFora = false;
        assertEquals(1, servico.reenviarPendentes(10));
        assertEquals(0, servico.reenviarPendentes(10)); // ja publicada: nao duplica

        assertEquals(List.of(s.getId()), publicados);
        assertTrue(banco.get(s.getId()).isPublicada());
    }

    @Test
    @DisplayName("Pedido ja publicado (worker parado) NAO e republicado: esta na fila duravel")
    void naoDuplicaPedidoQueJaEstaNaFila() {
        SolicitacaoTreinamento s = servico.solicitar("admin@empresa.com", null, false);
        relogioAtual = AGORA.plusSeconds(600);

        assertEquals(0, servico.reenviarPendentes(10));

        assertEquals(List.of(s.getId()), publicados);
    }

    @Test
    @DisplayName("Pedido recente demais nao e reenviado (evita corrida com a publicacao original)")
    void respeitaOTempoMinimo() {
        brokerFora = true;
        servico.solicitar("admin@empresa.com", null, false);
        brokerFora = false;
        relogioAtual = AGORA.plusSeconds(3);

        assertEquals(0, servico.reenviarPendentes(10));
    }

    @Test
    @DisplayName("Resultados do worker atualizam o pedido; mensagem repetida ou de id desconhecido e inofensiva")
    void registraResultados() {
        SolicitacaoTreinamento s = servico.solicitar("admin@empresa.com", null, false);

        servico.registrarResultado(new ResultadoDeTreinamento(s.getId(), StatusTreinamento.EM_EXECUCAO, null, null, null));
        assertEquals(StatusTreinamento.EM_EXECUCAO, servico.consultar(s.getId()).getStatus());

        ResultadoDeTreinamento concluido = new ResultadoDeTreinamento(s.getId(), StatusTreinamento.CONCLUIDO, "v7", 0.94, null);
        servico.registrarResultado(concluido);
        servico.registrarResultado(concluido); // entrega duplicada
        servico.registrarResultado(new ResultadoDeTreinamento("nao-existe", StatusTreinamento.CONCLUIDO, "v", 1.0, null));

        SolicitacaoTreinamento final_ = servico.consultar(s.getId());
        assertEquals(StatusTreinamento.CONCLUIDO, final_.getStatus());
        assertEquals("v7", final_.getVersaoModelo());
    }

    @Test
    @DisplayName("Consultar id inexistente lanca SolicitacaoNaoEncontradaException")
    void consultaInexistente() {
        assertThrows(SolicitacaoNaoEncontradaException.class, () -> servico.consultar("nao-existe"));
    }
}
