// RF01 (ja existente desde a AC1): cadastro e consulta de colaboradores e cursos, agora atras do Gateway.
AF.registrarAba({
    id: 'cadastro', titulo: 'Colaboradores e cursos', ordem: 1,
    componente: {
        props: ['sessao'],
        data() { return { alunos: [], cursos: [], matriculas: [], erro: '' }; },
        async mounted() {
            try {
                this.cursos = await AF.api('GET', '/api/cursos');
                if (this.sessao.papel === 'ADMIN') {
                    this.alunos = await AF.api('GET', '/api/alunos');
                } else {
                    this.alunos = [await AF.api('GET', '/api/alunos/' + this.sessao.alunoId)];
                    this.matriculas = await AF.api('GET', '/api/matriculas/aluno/' + this.sessao.alunoId);
                }
            } catch (e) { this.erro = e.message; }
        },
        template: `
        <div>
            <p v-if="erro" class="erro">{{ erro }}</p>
            <section class="cartao">
                <h2>{{ sessao.papel === 'ADMIN' ? 'Colaboradores' : 'Meu cadastro' }}</h2>
                <table class="tabela"><thead><tr><th>#</th><th>Nome</th><th>E-mail</th><th>Cursos extras</th></tr></thead>
                    <tbody><tr v-for="a in alunos" :key="a.id">
                        <td>{{ a.id }}</td><td>{{ a.nome }}</td><td>{{ a.email }}</td><td>{{ a.cursosAdicionaisDisponiveis }}</td>
                    </tr></tbody></table>
            </section>
            <section class="cartao">
                <h2>Cursos</h2>
                <table class="tabela"><thead><tr><th>#</th><th>Titulo</th><th>Area</th><th>Descricao</th></tr></thead>
                    <tbody><tr v-for="c in cursos" :key="c.id">
                        <td>{{ c.id }}</td><td>{{ c.titulo }}</td><td>{{ c.area }}</td><td>{{ c.descricao }}</td>
                    </tr></tbody></table>
            </section>
            <section class="cartao" v-if="matriculas.length">
                <h2>Minhas matriculas</h2>
                <table class="tabela"><thead><tr><th>Curso</th><th>Status</th><th>Media</th></tr></thead>
                    <tbody><tr v-for="m in matriculas" :key="m.id">
                        <td>{{ m.cursoTitulo }}</td><td>{{ m.status }}</td><td>{{ m.mediaFinal }}</td>
                    </tr></tbody></table>
            </section>
        </div>`
    }
});
