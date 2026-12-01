package com.example.grupo_1_gameeducator.treinamento.adapter.jpa;

import com.example.grupo_1_gameeducator.treinamento.RepositorioDeSolicitacoes;
import com.example.grupo_1_gameeducator.treinamento.SolicitacaoTreinamento;
import com.example.grupo_1_gameeducator.treinamento.StatusTreinamento;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

// AF (RF05): adapter de saida de persistencia, com mapeamento manual entre dominio e entidade.
@Component
public class RepositorioDeSolicitacoesJpa implements RepositorioDeSolicitacoes {

    private final SolicitacaoTreinamentoJpaRepository jpa;

    public RepositorioDeSolicitacoesJpa(SolicitacaoTreinamentoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public SolicitacaoTreinamento salvar(SolicitacaoTreinamento s) {
        return paraDominio(jpa.save(paraEntidade(s)));
    }

    @Override
    @Transactional
    public void marcarPublicada(String id) {
        jpa.marcarPublicada(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SolicitacaoTreinamento> buscar(String id) {
        return jpa.findById(id).map(RepositorioDeSolicitacoesJpa::paraDominio);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SolicitacaoTreinamento> listar() {
        return jpa.findAllByOrderByCriadaEmDesc().stream().map(RepositorioDeSolicitacoesJpa::paraDominio).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SolicitacaoTreinamento> naoPublicadasAte(Instant limite) {
        return jpa.findByPublicadaFalseAndStatusAndCriadaEmBeforeOrderByCriadaEmAsc(StatusTreinamento.PENDENTE, limite)
                .stream().map(RepositorioDeSolicitacoesJpa::paraDominio).toList();
    }

    private static SolicitacaoTreinamentoEntity paraEntidade(SolicitacaoTreinamento s) {
        return new SolicitacaoTreinamentoEntity(s.getId(), s.getSolicitadoPor(), s.getSemente(), s.isSimularFalha(),
                s.getCriadaEm(), s.isPublicada(), s.getStatus(), s.getAtualizadaEm(),
                s.getVersaoModelo(), s.getAcuracia(), s.getErro());
    }

    private static SolicitacaoTreinamento paraDominio(SolicitacaoTreinamentoEntity e) {
        return new SolicitacaoTreinamento(e.getId(), e.getSolicitadoPor(), e.getSemente(), e.isSimularFalha(),
                e.getCriadaEm(), e.isPublicada(), e.getStatus(), e.getAtualizadaEm(),
                e.getVersaoModelo(), e.getAcuracia(), e.getErro());
    }
}
