package com.example.grupo_1_gameeducator.competencias.adapter.jpa;

import com.example.grupo_1_gameeducator.competencias.LeitorDePerfil;
import com.example.grupo_1_gameeducator.competencias.PerfilDeCompetencia;
import com.example.grupo_1_gameeducator.domain.Matricula;
import com.example.grupo_1_gameeducator.domain.StatusMatricula;
import com.example.grupo_1_gameeducator.repository.AlunoRepository;
import com.example.grupo_1_gameeducator.repository.MatriculaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// AF (RF02): adapter de saida que monta o perfil a partir das matriculas ja cadastradas (RF01).
@Component
public class LeitorDePerfilJpa implements LeitorDePerfil {

    private final AlunoRepository alunos;
    private final MatriculaRepository matriculas;

    public LeitorDePerfilJpa(AlunoRepository alunos, MatriculaRepository matriculas) {
        this.alunos = alunos;
        this.matriculas = matriculas;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PerfilDeCompetencia> perfilDe(Long alunoId) {
        if (alunoId == null || !alunos.existsById(alunoId)) {
            return Optional.empty();
        }
        List<Matricula> concluidas = matriculas.findByAlunoId(alunoId).stream()
                .filter(m -> m.getStatus() == StatusMatricula.CONCLUIDO)
                .toList();

        double media = concluidas.stream()
                .map(Matricula::getMediaFinal)
                .filter(nota -> nota != null)
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);

        return Optional.of(new PerfilDeCompetencia(0, concluidas.size(), Math.round(media * 10) / 10.0, 0, false, false));
    }
}
