// Pacote C (RF03/RNF04): recomendacao com RAG. Mostra o texto gerado E as fontes citadas.
AF.registrarAba({
    id: 'recomendacao', titulo: 'Recomendacao (RAG)', ordem: 4,
    componente: {
        props: ['sessao'],
        data() {
            return {
                alunos: [], alunoId: null, objetivo: 'Quero aprender DevOps e automatizar entregas',
                resposta: null, erro: '', carregando: false, abertos: {}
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
        computed: {
            aviso() {
                if (!this.resposta) return '';
                if (this.resposta.origem === 'INDISPONIVEL') return 'O servico de busca esta fora do ar; o restante do sistema continua funcionando.';
                if (this.resposta.origem === 'RAG_SEM_LLM') return 'O gerador de texto esta indisponivel; abaixo estao os trechos recuperados.';
                if (this.resposta.origem === 'SEM_RESULTADOS') return 'Nenhum documento institucional fala sobre esse objetivo.';
                return '';
            }
        },
        methods: {
            async pedir() {
                this.erro = ''; this.resposta = null; this.carregando = true; this.abertos = {};
                try {
                    this.resposta = await AF.api('POST', '/api/v1/recomendacoes', {
                        alunoId: this.alunoId, objetivo: this.objetivo
                    });
                } catch (e) { this.erro = e.message; }
                this.carregando = false;
            },
            alternar(i) { this.abertos = { ...this.abertos, [i]: !this.abertos[i] }; }
        },
        template: `
        <section class="cartao">
            <h2>Recomendacao de trilha (RAG)</h2>
            <p class="ajuda">A busca acontece nos documentos institucionais (ia-service) e o texto e gerado pelo
                agent-service com Spring AI. Sem chave de API o modo e "stub": o fluxo e o mesmo, sem custo.</p>
            <p v-if="erro" class="erro">{{ erro }}</p>
            <div class="linha">
                <label v-if="sessao.papel === 'ADMIN'">Colaborador
                    <select v-model="alunoId"><option v-for="a in alunos" :key="a.id" :value="a.id">{{ a.nome }}</option></select>
                </label>
                <label>Objetivo de aprendizado <input type="text" maxlength="300" v-model="objetivo"></label>
                <button class="botao" @click="pedir" :disabled="carregando || !alunoId">{{ carregando ? 'Consultando...' : 'Recomendar' }}</button>
            </div>
            <div v-if="resposta" class="resultado">
                <p v-if="aviso" class="erro">{{ aviso }}</p>
                <pre class="texto-ia">{{ resposta.texto }}</pre>
                <p class="ajuda">
                    modo: <strong>{{ resposta.modoLlm }}</strong> &middot;
                    origem: {{ resposta.origem }} &middot;
                    perfil considerado: {{ resposta.perfilConsiderado ? 'sim' : 'nao' }}
                    <span v-if="resposta.emCache"> &middot; resposta do cache (sem novo custo)</span>
                </p>
                <template v-if="resposta.fontes.length">
                    <h3>Fontes</h3>
                    <ul class="fontes">
                        <li v-for="(f, i) in resposta.fontes" :key="i">
                            <a href="#" @click.prevent="alternar(i)">[{{ i + 1 }}] {{ f.documento }} &mdash; {{ f.secao }}</a>
                            <span class="ajuda"> (relevancia {{ f.score }})</span>
                            <blockquote v-if="abertos[i]">{{ f.trecho }}</blockquote>
                        </li>
                    </ul>
                </template>
            </div>
        </section>`
    }
});
