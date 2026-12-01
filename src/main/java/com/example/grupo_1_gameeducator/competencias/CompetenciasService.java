package com.example.grupo_1_gameeducator.competencias;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// AF (RF02/RNF01): caso de uso, package-private como nos modulos Conquistas e Recomendacoes.
// Depende so das portas; nao sabe que do outro lado ha HTTP, Python ou banco de dados.
@Service
class CompetenciasService implements CompetenciasApi {

    private static final Logger LOG = LoggerFactory.getLogger(CompetenciasService.class);

    private final LeitorDePerfil leitor;
    private final ClassificadorDeCompetencia classificador;

    CompetenciasService(LeitorDePerfil leitor, ClassificadorDeCompetencia classificador) {
        this.leitor = leitor;
        this.classificador = classificador;
    }

    @Override
    public Classificacao classificar(Long alunoId, Integer mesesExperiencia, Integer horasEstudoSemana,
                                     Boolean conheceRest, Boolean conheceBd) {
        PerfilDeCompetencia perfil = leitor.perfilDe(alunoId)
                .orElseThrow(() -> new ColaboradorNaoEncontradoException(alunoId))
                .comInformados(mesesExperiencia, horasEstudoSemana, conheceRest, conheceBd);

        try {
            return Classificacao.doModelo(alunoId, classificador.classificar(perfil));
        } catch (ClassificadorIndisponivelException e) {
            LOG.warn("Servico de ML indisponivel; respondendo sem classificacao (aluno {}): {}", alunoId, e.getMessage());
            return Classificacao.indisponivel(alunoId);
        }
    }
}
