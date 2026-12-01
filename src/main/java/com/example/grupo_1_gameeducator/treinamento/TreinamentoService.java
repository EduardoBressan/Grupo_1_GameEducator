package com.example.grupo_1_gameeducator.treinamento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

// AF (RF05/RNF02): caso de uso, package-private como nos demais modulos.
// A ordem em solicitar() e a garantia do RNF02: primeiro GRAVA, depois tenta publicar.
@Service
class TreinamentoService implements TreinamentoApi {

    private static final Logger LOG = LoggerFactory.getLogger(TreinamentoService.class);
    private static final int SEMENTE_PADRAO = 42;

    private final RepositorioDeSolicitacoes repositorio;
    private final PublicadorDePedidos publicador;
    private final Clock relogio;

    TreinamentoService(RepositorioDeSolicitacoes repositorio, PublicadorDePedidos publicador, Clock relogio) {
        this.repositorio = repositorio;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    @Override
    public SolicitacaoTreinamento solicitar(String solicitadoPor, Integer semente, boolean simularFalha) {
        SolicitacaoTreinamento nova = SolicitacaoTreinamento.nova(
                solicitadoPor, semente != null ? semente : SEMENTE_PADRAO, simularFalha, Instant.now(relogio));
        SolicitacaoTreinamento gravada = repositorio.salvar(nova);
        try {
            publicador.publicar(gravada);
            repositorio.marcarPublicada(gravada.getId());
            gravada.marcarPublicada();
        } catch (PublicacaoIndisponivelException e) {
            // Nao e erro para o usuario: o pedido esta gravado como PENDENTE e sera reenviado.
            LOG.warn("Mensageria indisponivel; pedido {} fica PENDENTE para reenvio: {}", gravada.getId(), e.getMessage());
        }
        return gravada;
    }

    @Override
    public SolicitacaoTreinamento consultar(String id) {
        return repositorio.buscar(id).orElseThrow(() -> new SolicitacaoNaoEncontradaException(id));
    }

    @Override
    public List<SolicitacaoTreinamento> listar() {
        return repositorio.listar();
    }

    @Override
    public void registrarResultado(ResultadoDeTreinamento resultado) {
        Optional<SolicitacaoTreinamento> encontrada = repositorio.buscar(resultado.id());
        if (encontrada.isEmpty()) {
            LOG.warn("Resultado para pedido desconhecido {} ignorado.", resultado.id());
            return;
        }
        SolicitacaoTreinamento solicitacao = encontrada.get();
        if (solicitacao.aplicar(resultado, Instant.now(relogio))) {
            repositorio.salvar(solicitacao);
        }
    }

    @Override
    public int reenviarPendentes(long minimoSegundos) {
        Instant limite = Instant.now(relogio).minusSeconds(minimoSegundos);
        int reenviados = 0;
        for (SolicitacaoTreinamento pendente : repositorio.naoPublicadasAte(limite)) {
            try {
                publicador.publicar(pendente);
                repositorio.marcarPublicada(pendente.getId());
                reenviados++;
            } catch (PublicacaoIndisponivelException e) {
                LOG.warn("Reenvio do pedido {} adiado: {}", pendente.getId(), e.getMessage());
                break; // broker segue fora: nao adianta tentar os demais agora
            }
        }
        return reenviados;
    }
}
