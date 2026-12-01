package br.edu.facens.agent.agente.adapter.ai;

import br.edu.facens.agent.agente.Ferramentas;
import br.edu.facens.agent.agente.PlanejadorPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// RF04/RNF05: agente SEM LLM (modo padrao). Decide a ferramenta por palavras-chave, chamando exatamente as
// mesmas ferramentas do dominio: o fluxo de proposta e autorizacao e identico ao do modo com LLM.
// Existe para o docker compose funcionar sem chave e para os testes nao dependerem de rede.
// Tambem e usado com LLM_MODE=openai quando AGENTE_PLANEJADOR=deterministico (complemento exato do PlanejadorSpringAi).
@Component
@ConditionalOnExpression("'${llm.mode:stub}' != 'openai' or '${agente.planejador:llm}' == 'deterministico'")
public class PlanejadorDeterministico implements PlanejadorPort {

    private static final Pattern ID_DE_CURSO = Pattern.compile("(?:curso|id)\\D{0,12}(\\d{1,6})");

    @Override
    public String planejar(String instrucaoDoSistema, String pergunta, Ferramentas ferramentas) {
        String texto = pergunta.toLowerCase(Locale.ROOT);
        StringBuilder resposta = new StringBuilder("[modo stub, sem LLM] ");

        if (contem(texto, "treinar", "treinamento", "retreinar")) {
            return resposta.append(ferramentas.proporTreinamentoDoModelo()).toString();
        }
        // A intencao de CONSULTA vem antes da de acao: "minhas matriculas" nao pode virar pedido de matricula.
        if (contem(texto, "minhas matricul", "meus cursos", "minha media", "minhas notas", "meu historico")) {
            return resposta.append(ferramentas.minhasMatriculas()).toString();
        }
        if (contem(texto, "matricul", "inscrev", "quero fazer")) {
            Matcher id = ID_DE_CURSO.matcher(texto);
            if (id.find()) {
                return resposta.append(ferramentas.proporMatricula(Long.valueOf(id.group(1)))).toString();
            }
            return resposta.append("Para propor a matricula eu preciso do id do curso.\n")
                    .append(ferramentas.listarCursos()).toString();
        }
        if (contem(texto, "curso", "catalogo", "trilha", "aprender")) {
            return resposta.append(ferramentas.listarCursos()).toString();
        }
        return resposta.append("Posso listar os cursos do catalogo, mostrar suas matriculas ou propor uma matricula. ")
                .append("Experimente: \"quais cursos existem?\" ou \"quero me matricular no curso 2\".").toString();
    }

    @Override
    public String modo() {
        return "stub";
    }

    private static boolean contem(String texto, String... termos) {
        for (String termo : termos) {
            if (texto.contains(termo)) {
                return true;
            }
        }
        return false;
    }
}
