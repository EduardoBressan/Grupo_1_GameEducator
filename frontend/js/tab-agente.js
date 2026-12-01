// Pacote D (RF04/RNF03): agente com autorizacao explicita do usuario.
AF.registrarAba({
    id: 'agente', titulo: 'Assistente (agente)', ordem: 5,
    componente: {
        props: ['sessao'],
        data() {
            return {
                pergunta: 'Quais cursos existem no catalogo?',
                conversa: [], propostas: [], auditoria: [],
                erro: '', enviando: false, modo: '', mostrarAuditoria: false
            };
        },
        async mounted() { await this.carregarPropostas(); },
        methods: {
            async carregarPropostas() {
                try { this.propostas = await AF.api('GET', '/api/v1/agente/propostas'); }
                catch (e) { this.erro = e.message; }
            },
            async perguntar() {
                if (!this.pergunta.trim()) return;
                this.erro = ''; this.enviando = true;
                const minha = this.pergunta;
                try {
                    const r = await AF.api('POST', '/api/v1/agente/conversas', { pergunta: minha });
                    this.modo = r.modo;
                    this.conversa.push({ de: 'eu', texto: minha });
                    this.conversa.push({ de: 'agente', texto: r.texto });
                    this.pergunta = '';
                    await this.carregarPropostas();
                } catch (e) { this.erro = e.message; }
                this.enviando = false;
            },
            async decidir(proposta, decisao) {
                this.erro = '';
                try {
                    const r = await AF.api('POST', '/api/v1/agente/propostas/' + proposta.id + '/' + decisao);
                    this.conversa.push({ de: 'agente', texto: r.resultado || ('Proposta ' + r.status) });
                    await this.carregarPropostas();
                } catch (e) { this.erro = e.message; }
            },
            async verAuditoria() {
                this.erro = '';
                try {
                    this.auditoria = await AF.api('GET', '/api/v1/agente/auditoria?quantidade=30');
                    this.mostrarAuditoria = true;
                } catch (e) { this.erro = e.message; }
            },
            hora(iso) { return iso ? new Date(iso).toLocaleTimeString('pt-BR') : ''; }
        },
        computed: {
            pendentes() { return this.propostas.filter(p => p.aguardandoAutorizacao); },
            decididas() { return this.propostas.filter(p => !p.aguardandoAutorizacao); }
        },
        template: `
        <div>
            <p v-if="erro" class="erro">{{ erro }}</p>

            <section class="cartao">
                <h2>Assistente de capacitacao</h2>
                <p class="ajuda">O agente consulta seus dados e o catalogo. Para qualquer acao que mude algo,
                    ele cria uma solicitacao e <strong>espera a sua autorizacao</strong>: nada e executado sem o seu "sim".
                    <span v-if="modo"> Modo atual: <strong>{{ modo }}</strong>.</span></p>
                <div class="conversa">
                    <p v-for="(m, i) in conversa" :key="i" :class="m.de === 'eu' ? 'fala-eu' : 'fala-agente'">
                        <strong>{{ m.de === 'eu' ? 'Voce' : 'Assistente' }}:</strong>
                        <span class="texto-ia">{{ m.texto }}</span>
                    </p>
                </div>
                <div class="linha">
                    <label>Sua pergunta
                        <input type="text" maxlength="500" v-model="pergunta" @keyup.enter="perguntar">
                    </label>
                    <button class="botao" @click="perguntar" :disabled="enviando">{{ enviando ? 'Pensando...' : 'Perguntar' }}</button>
                </div>
            </section>

            <section class="cartao" v-if="pendentes.length">
                <h2>Acoes aguardando sua autorizacao</h2>
                <div v-for="p in pendentes" :key="p.id" class="proposta">
                    <p><strong>{{ p.descricao }}</strong></p>
                    <p class="ajuda">tipo {{ p.tipo }} &middot; criada {{ hora(p.criadaEm) }} &middot;
                        vale ate {{ hora(p.expiraEm) }}</p>
                    <div class="linha">
                        <button class="botao" @click="decidir(p, 'aprovar')">Autorizar</button>
                        <button class="botao botao-perigo" @click="decidir(p, 'recusar')">Recusar</button>
                    </div>
                </div>
            </section>

            <section class="cartao" v-if="decididas.length">
                <h2>Historico de acoes</h2>
                <table class="tabela"><thead><tr><th>Acao</th><th>Status</th><th>Resultado</th></tr></thead>
                    <tbody><tr v-for="p in decididas" :key="p.id">
                        <td>{{ p.descricao }}</td><td><strong>{{ p.status }}</strong></td><td>{{ p.resultado }}</td>
                    </tr></tbody></table>
            </section>

            <section class="cartao" v-if="sessao.papel === 'ADMIN'">
                <h2>Auditoria do agente</h2>
                <p class="ajuda">Toda consulta e toda acao do agente ficam registradas, com o e-mail mascarado
                    e sem o conteudo das perguntas.</p>
                <button class="botao botao-pequeno" @click="verAuditoria">Carregar ultimos eventos</button>
                <table class="tabela" v-if="mostrarAuditoria">
                    <thead><tr><th>Hora</th><th>Usuario</th><th>Papel</th><th>Acao</th><th>Detalhe</th><th>Permitido</th></tr></thead>
                    <tbody><tr v-for="(e, i) in auditoria" :key="i">
                        <td>{{ hora(e.quando) }}</td><td>{{ e.usuario }}</td><td>{{ e.papel }}</td>
                        <td>{{ e.acao }}</td><td>{{ e.detalhe }}</td>
                        <td>{{ e.permitido ? 'sim' : 'NAO' }}</td>
                    </tr></tbody></table>
            </section>
        </div>`
    }
});
