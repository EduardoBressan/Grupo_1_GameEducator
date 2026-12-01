package com.example.grupo_1_gameeducator.config;

import com.example.grupo_1_gameeducator.acesso.AcessoApi;
import com.example.grupo_1_gameeducator.acesso.Papel;
import com.example.grupo_1_gameeducator.domain.Aluno;
import com.example.grupo_1_gameeducator.domain.Curso;
import com.example.grupo_1_gameeducator.domain.Matricula;
import com.example.grupo_1_gameeducator.repository.AlunoRepository;
import com.example.grupo_1_gameeducator.repository.CursoRepository;
import com.example.grupo_1_gameeducator.repository.MatriculaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

// AF: carga de dados de exemplo para o `docker compose up --build` funcionar sem passo manual.
// Ligada por dados.exemplo=true (ja ligada no docker-compose). E idempotente: so carrega se estiver vazio.
@Component
@ConditionalOnProperty(name = "dados.exemplo", havingValue = "true")
public class DadosDeExemplo implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DadosDeExemplo.class);

    private final CursoRepository cursos;
    private final AlunoRepository alunos;
    private final MatriculaRepository matriculas;
    private final AcessoApi acesso;

    public DadosDeExemplo(CursoRepository cursos, AlunoRepository alunos, MatriculaRepository matriculas,
                          AcessoApi acesso) {
        this.cursos = cursos;
        this.alunos = alunos;
        this.matriculas = matriculas;
        this.acesso = acesso;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (cursos.count() == 0) {
            carregarCursos();
        }
        if (alunos.count() == 0) {
            carregarColaboradores();
        }
        acesso.registrar("admin@empresa.com", "admin123", Papel.ADMIN, null);
        alunos.findAll().forEach(aluno -> {
            if (aluno.getEmail() != null) {
                String primeiroNome = aluno.getNome().split(" ")[0].toLowerCase();
                acesso.registrar(aluno.getEmail(), primeiroNome + "123", Papel.COLABORADOR, aluno.getId());
            }
        });
        LOG.info("Dados de exemplo prontos. Logins: admin@empresa.com/admin123, ana@empresa.com/ana123, bruno@empresa.com/bruno123");
    }

    private void carregarCursos() {
        cursos.saveAll(List.of(
                new Curso("Estruturas de Dados", "Listas, pilhas, filas, arvores e grafos.", "Programacao"),
                new Curso("Algoritmos Avancados", "Complexidade, programacao dinamica e grafos.", "Programacao"),
                new Curso("Testes Automatizados", "TDD, BDD, JUnit e cobertura de testes.", "Programacao"),
                new Curso("Arquitetura de Software", "Monolito modular, microsservicos e C4.", "Programacao"),
                new Curso("DevOps Essencial", "Docker, CI/CD e observabilidade.", "Programacao"),
                new Curso("Fundamentos de Design", "Cor, tipografia e composicao.", "Design"),
                new Curso("Design de Interfaces", "Prototipacao e usabilidade.", "Design"),
                new Curso("Marketing Digital", "Funil, metricas e canais digitais.", "Marketing")));
    }

    private void carregarColaboradores() {
        Aluno ana = alunos.save(new Aluno("Ana Souza", "ana@empresa.com"));
        Aluno bruno = alunos.save(new Aluno("Bruno Lima", "bruno@empresa.com"));
        alunos.save(new Aluno("Carla Dias", "carla@empresa.com"));

        List<Curso> todos = cursos.findAll();
        // Ana: 5 cursos concluidos com notas altas. Bruno: 2 concluidos com notas medias. Carla: nenhum.
        double[] notasAna = {9.0, 8.5, 9.5, 8.0, 9.0};
        for (int i = 0; i < notasAna.length && i < todos.size(); i++) {
            Matricula m = new Matricula(ana, todos.get(i));
            m.concluirCom(notasAna[i]);
            matriculas.save(m);
        }
        double[] notasBruno = {6.5, 7.0};
        for (int i = 0; i < notasBruno.length && i < todos.size(); i++) {
            Matricula m = new Matricula(bruno, todos.get(i));
            m.concluirCom(notasBruno[i]);
            matriculas.save(m);
        }
    }
}
