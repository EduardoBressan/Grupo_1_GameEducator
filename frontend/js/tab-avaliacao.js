// RF06: qualidade do RAG com RAGAS. Lista as execucoes do RAG, pede a avaliacao e acompanha o
// resultado. Mesma ideia da tela /evaluation da V5.3.2, aqui em Vue e atras do Gateway.
//
// Nenhuma nota e inventada: metrica sem valor numerico aparece como "nao calculada", e sem chave
// da OpenAI a tela diz que falta a chave em vez de mostrar zero.
AF.registrarAba({
    id: 'avaliacao', titulo: 'Qualidade do RAG (RAGAS)', ordem: 6,
    componente: {
        props: ['sessao'],
        data() {
            return {
                execucoes: [], carregandoExecucoes: false, erro: '',
                referencias: {}, avaliacaoId: '', resultado: null, aviso: '',
                relogio: null, abertos: {}
            };
        },
        async mounted() {
            await this.carregarExecucoes();
        },
        // Para a consulta automatica ao sair da aba, para nao bater no servidor a toa.
        unmounted() {
            this.pararRelogio();
        },
        computed: {
            metricas() {
                return [
                    { chave: 'faithfulness', rotulo: 'Fidelidade (faithfulness)' },
                    { chave: 'answer_relevancy', rotulo: 'Relevancia da resposta' },
                    { chave: 'context_precision', rotulo: 'Precisao do contexto' },
                    { chave: 'context_recall', rotulo: 'Recall do contexto' }
                ];
            },
            emAndamento() {
                return this.resultado && this.resultado.status === 'EXECUTANDO';
            }
        },
        methods: {
            async carregarExecucoes() {
                this.erro = ''; this.carregandoExecucoes = true;
                try {
                    this.execucoes = await AF.api('GET', '/api/v1/avaliacoes/execucoes');
                } catch (e) { this.erro = e.message; }
                this.carregandoExecucoes = false;
            },
            async avaliar(execucao) {
                this.erro = ''; this.aviso = ''; this.resultado = null;
                try {
                    const inicio = await AF.api('POST', '/api/v1/avaliacoes', {
                        execucaoId: execucao.id,
                        referencia: this.referencias[execucao.id] || ''
                    });
                    this.avaliacaoId = inicio.avaliacaoId;
                    this.aviso = 'Avaliacao iniciada. O calculo roda fora do pedido; a tela atualiza sozinha.';
                    this.iniciarRelogio();
                } catch (e) { this.erro = e.message; }
            },
            async consultar() {
                if (!this.avaliacaoId) { this.erro = 'Informe o identificador da avaliacao.'; return; }
                this.erro = '';
                try {
                    this.resultado = await AF.api('GET', '/api/v1/avaliacoes/' + encodeURIComponent(this.avaliacaoId));
                    if (this.resultado.status !== 'EXECUTANDO') this.pararRelogio();
                } catch (e) {
                    this.erro = e.message;
                    this.pararRelogio();
                }
            },
            iniciarRelogio() {
                this.pararRelogio();
                this.consultar();
                this.relogio = setInterval(() => {
                    if (!document.hidden) this.consultar();
                }, 5000);
            },
            pararRelogio() {
                if (this.relogio) { clearInterval(this.relogio); this.relogio = null; }
            },
            nota(chave) {
                if (!this.resultado || !this.resultado.notas) return null;
                const valor = this.resultado.notas[chave];
                return typeof valor === 'number' ? valor : null;
            },
            // Metrica pedida mas sem nota e diferente de metrica que nem foi pedida: a tela diz qual e qual.
            situacao(chave) {
                const pedida = (this.resultado.metricasPedidas || []).indexOf(chave) >= 0;
                if (!pedida) return 'Nao pedida (precisa da resposta de referencia).';
                return 'Pedida, mas sem nota numerica. Veja o motivo abaixo.';
            },
            percentual(valor) { return (valor * 100).toFixed(1) + '%'; },
            alternar(id) { this.abertos = { ...this.abertos, [id]: !this.abertos[id] }; }
        },
        template: `
        <section class="cartao">
            <h2>Qualidade das respostas do RAG (RAGAS)</h2>
            <p class="ajuda">Primeiro gere uma recomendacao na aba anterior. Aqui a execucao e avaliada por um
                servico Python separado, que usa o RAGAS com um LLM como juiz. A avaliacao e assincrona e nao
                entra no caminho do usuario: ninguem espera a nota para receber a recomendacao.</p>
            <p v-if="erro" class="erro">{{ erro }}</p>
            <p v-if="aviso" class="ok">{{ aviso }}</p>

            <h3>Execucoes do RAG</h3>
            <p v-if="carregandoExecucoes" class="ajuda">Carregando...</p>
            <p v-else-if="!execucoes.length" class="ajuda">
                Nenhuma execucao registrada ainda. Peca uma recomendacao na aba "Recomendacao (RAG)".
            </p>
            <div v-for="e in execucoes" :key="e.id" class="execucao">
                <p><strong>Pergunta:</strong> {{ e.pergunta }}</p>
                <p class="ajuda">origem: {{ e.origem }} &middot; {{ e.contextos.length }} trecho(s) recuperado(s)
                    &middot; colaborador {{ e.alunoId }}</p>
                <p><a href="#" @click.prevent="alternar(e.id)">
                    {{ abertos[e.id] ? 'ocultar' : 'ver' }} a resposta e os trechos avaliados</a></p>
                <div v-if="abertos[e.id]">
                    <pre class="texto-ia">{{ e.resposta }}</pre>
                    <ul class="fontes"><li v-for="(c, i) in e.contextos" :key="i">{{ c }}</li></ul>
                </div>
                <label>Resposta de referencia (opcional; habilita precisao e recall de contexto)
                    <input type="text" maxlength="2000" v-model="referencias[e.id]"
                           placeholder="Ex.: A trilha de DevOps comeca pelo modulo de containers.">
                </label>
                <p>
                    <button class="botao" @click="avaliar(e)" :disabled="!e.avaliavel">Avaliar com RAGAS</button>
                    <span v-if="!e.avaliavel" class="ajuda"> Sem documento recuperado: nao ha o que medir.</span>
                </p>
            </div>

            <h3>Resultado da avaliacao</h3>
            <div class="linha">
                <label>Identificador <input type="text" v-model="avaliacaoId" placeholder="id da avaliacao"></label>
                <button class="botao-claro" @click="consultar">Consultar</button>
            </div>
            <p v-if="emAndamento" class="ajuda">Avaliacao em andamento. A tela consulta de novo a cada 5 segundos.</p>

            <div v-if="resultado && resultado.status === 'FALHOU'" class="erro">
                <p v-if="resultado.motivo === 'SEM_CHAVE'">
                    A avaliacao nao rodou porque falta a chave da OpenAI. O RAGAS usa um LLM como juiz:
                    preencha OPENAI_API_KEY no arquivo .env e suba de novo. Nenhuma nota e exibida sem medicao.
                </p>
                <p v-else>A avaliacao falhou: {{ resultado.erro }}</p>
            </div>

            <div v-if="resultado && resultado.status === 'CONCLUIDA'" class="resultado">
                <div v-for="m in metricas" :key="m.chave" class="metrica">
                    <strong>{{ m.rotulo }}</strong>
                    <template v-if="nota(m.chave) !== null">
                        <p>{{ percentual(nota(m.chave)) }} &middot;
                            {{ nota(m.chave) >= 0.7 ? 'atinge o limiar didatico de 70%' : 'abaixo do limiar didatico de 70%' }}</p>
                        <div class="barra"><div class="barra-valor" :style="{ width: percentual(nota(m.chave)) }"
                             :class="nota(m.chave) >= 0.7 ? 'barra-boa' : 'barra-baixa'"></div><div class="barra-limiar"></div></div>
                    </template>
                    <p v-else class="ajuda">{{ situacao(m.chave) }}</p>
                </div>
                <p class="ajuda">Referencia informada: {{ resultado.referenciaInformada ? 'sim' : 'nao' }}.
                    Sem referencia o RAGAS so calcula fidelidade e relevancia.</p>
            </div>
        </section>`
    }
});
