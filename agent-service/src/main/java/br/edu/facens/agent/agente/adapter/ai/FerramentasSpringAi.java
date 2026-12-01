package br.edu.facens.agent.agente.adapter.ai;

import br.edu.facens.agent.agente.Ferramentas;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

// RF04: embrulha as ferramentas do dominio como "tools" do Spring AI. So isto conhece o framework.
// Nenhuma ferramenta recebe identidade: o aluno e o papel vem do token, dentro de FerramentasDaSessao.
public class FerramentasSpringAi {

    private final Ferramentas ferramentas;

    public FerramentasSpringAi(Ferramentas ferramentas) {
        this.ferramentas = ferramentas;
    }

    @Tool(description = "Lista os cursos do catalogo da plataforma, com id, titulo e area.")
    public String listarCursos() {
        return ferramentas.listarCursos();
    }

    @Tool(description = "Lista as matriculas do proprio usuario logado, com status e media.")
    public String minhasMatriculas() {
        return ferramentas.minhasMatriculas();
    }

    @Tool(description = "Propoe matricular o usuario logado em um curso. NAO executa a matricula: "
            + "cria uma solicitacao que o usuario precisa autorizar na tela.")
    public String proporMatricula(@ToolParam(description = "Id do curso no catalogo") Long cursoId) {
        return ferramentas.proporMatricula(cursoId);
    }

    @Tool(description = "Propoe um novo treinamento do modelo de classificacao (somente administradores). "
            + "NAO executa: cria uma solicitacao que precisa de autorizacao.")
    public String proporTreinamentoDoModelo() {
        return ferramentas.proporTreinamentoDoModelo();
    }
}
