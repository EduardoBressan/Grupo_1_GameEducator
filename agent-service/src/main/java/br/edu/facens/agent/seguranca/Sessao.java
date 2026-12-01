package br.edu.facens.agent.seguranca;

// Quem esta chamando o servico, lido do token JWT. alunoId e nulo para o ADMIN.
// token guarda o JWT original: o agente o repassa ao Core ao executar uma acao aprovada.
public record Sessao(String email, String papel, Long alunoId, String token) {

    public boolean ehAdmin() {
        return "ADMIN".equals(papel);
    }

    // Colaborador so enxerga o proprio aluno; ADMIN enxerga qualquer um.
    public boolean podeVerAluno(Long id) {
        return ehAdmin() || (alunoId != null && alunoId.equals(id));
    }
}
