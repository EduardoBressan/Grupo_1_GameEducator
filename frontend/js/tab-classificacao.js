// Pacote A (RF02/RNF01): classificacao do nivel de competencia por ML.
AF.registrarAba({
    id: 'classificacao', titulo: 'Classificacao (ML)', ordem: 2,
    componente: {
        props: ['sessao'],
        data() {
            return {
                alunos: [], alunoId: null, resultado: null, erro: '', carregando: false,
                form: { mesesExperiencia: 12, horasEstudoSemana: 5, conheceRest: false, conheceBd: false }
            };
        },
        async mounted() {
            try {
                if (this.sessao.papel === 'ADMIN') {
                    this.alunos = await AF.api('GET', '/api/alunos');
                    if (this.alunos.length) this.alunoId = this.alunos[0].id;
                } else {
                    this.alunoId = this.sessao.alunoId;
                }
            } catch (e) { this.erro = e.message; }
        },
        methods: {
            async classificar() {
                this.erro = ''; this.resultado = null; this.carregando = true;
                try {
                    this.resultado = await AF.api('POST', '/api/v1/colaboradores/' + this.alunoId + '/classificacao', this.form);
                } catch (e) { this.erro = e.message; }
                this.carregando = false;
            },
            pct(v) { return Math.round(v * 100) + '%'; }
        },
        template: `
        <section class="cartao">
            <h2>Classificacao de nivel de competencia (ML)</h2>
            <p class="ajuda">Cursos concluidos e media vem das matriculas; o restante voce informa. O modelo roda no ia-service (Python).</p>
            <p v-if="erro" class="erro">{{ erro }}</p>
            <div class="linha">
                <label v-if="sessao.papel === 'ADMIN'">Colaborador
                    <select v-model="alunoId"><option v-for="a in alunos" :key="a.id" :value="a.id">{{ a.nome }}</option></select>
                </label>
                <label>Meses de experiencia <input type="number" min="0" max="600" v-model.number="form.mesesExperiencia"></label>
                <label>Horas de estudo/semana <input type="number" min="0" max="100" v-model.number="form.horasEstudoSemana"></label>
                <label class="marcar"><input type="checkbox" v-model="form.conheceRest"> Conhece REST</label>
                <label class="marcar"><input type="checkbox" v-model="form.conheceBd"> Conhece banco de dados</label>
                <button class="botao" @click="classificar" :disabled="carregando || !alunoId">{{ carregando ? 'Classificando...' : 'Classificar' }}</button>
            </div>
            <div v-if="resultado" class="resultado">
                <p v-if="resultado.classificado"><strong>Nivel: {{ resultado.nivel }}</strong> <span class="ajuda">(modelo {{ resultado.versaoDoModelo }})</span></p>
                <p v-else class="erro">{{ resultado.mensagem }}</p>
                <ul v-if="resultado.classificado">
                    <li v-for="(p, nivel) in resultado.probabilidades" :key="nivel">{{ nivel }}: {{ pct(p) }}</li>
                </ul>
            </div>
        </section>`
    }
});
