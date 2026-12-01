package com.example.grupo_1_gameeducator.competencias;

// AF (RF02): caracteristicas do colaborador que o modelo de ML recebe.
// Cursos concluidos e media vem das matriculas; o restante e informado na chamada (nao existe no cadastro).
public record PerfilDeCompetencia(
        int mesesExperiencia,
        int cursosConcluidos,
        double mediaAvaliacoes,
        int horasEstudoSemana,
        boolean conheceRest,
        boolean conheceBd) {

    // Valores que o colaborador informa; o que vier nulo assume o padrao (0 / false).
    public PerfilDeCompetencia comInformados(Integer meses, Integer horas, Boolean rest, Boolean bd) {
        return new PerfilDeCompetencia(
                meses != null ? meses : mesesExperiencia,
                cursosConcluidos,
                mediaAvaliacoes,
                horas != null ? horas : horasEstudoSemana,
                rest != null ? rest : conheceRest,
                bd != null ? bd : conheceBd);
    }
}
