// Pacote B (RF05/RNF02): solicitar e acompanhar o treinamento assincrono do modelo de ML.
AF.registrarAba({
    id: 'treinamento', titulo: 'Treinamento (ML)', ordem: 3,
    componente: {
        props: ['sessao'],
        data() { return { itens: [], erro: '', enviando: false, simularFalha: false, temporizador: null }; },
        mounted() {
            if (this.sessao.papel !== 'ADMIN') return;
            this.atualizar();
            this.temporizador = setInterval(this.atualizar, 3000); // acompanha o andamento sem recarregar
        },
        beforeUnmount() { clearInterval(this.temporizador); },
        methods: {
            async atualizar() {
                try { this.itens = await AF.api('GET', '/api/v1/treinamentos'); this.erro = ''; }
                catch (e) { this.erro = e.message; }
            },
            async solicitar() {
                this.enviando = true;
                try {
                    await AF.api('POST', '/api/v1/treinamentos', { simularFalha: this.simularFalha });
                    await this.atualizar();
                } catch (e) { this.erro = e.message; }
                this.enviando = false;
            },
            hora(iso) { return iso ? new Date(iso).toLocaleTimeString('pt-BR') : ''; },
            acc(v) { return v == null ? '' : Math.round(v * 100) + '%'; }
        },
        template: `
        <section class="cartao">
            <h2>Treinamento do modelo (assincrono)</h2>
            <p v-if="sessao.papel !== 'ADMIN'" class="ajuda">Somente administradores solicitam treinamentos.</p>
            <template v-else>
                <p class="ajuda">O pedido e aceito na hora (202) e processado em segundo plano por um worker via RabbitMQ.
                    Mesmo com o worker parado, o pedido fica gravado e na fila.</p>
                <p v-if="erro" class="erro">{{ erro }}</p>
                <div class="linha">
                    <button class="botao" @click="solicitar" :disabled="enviando">{{ enviando ? 'Enviando...' : 'Solicitar treinamento' }}</button>
                    <label class="marcar"><input type="checkbox" v-model="simularFalha"> Simular falha (demo: retentativas e DLQ)</label>
                </div>
                <table class="tabela"><thead><tr><th>Pedido</th><th>Status</th><th>Criado</th><th>Atualizado</th><th>Modelo</th><th>Acuracia</th><th>Detalhe</th></tr></thead>
                    <tbody><tr v-for="t in itens" :key="t.id">
                        <td>{{ t.id.substring(0, 8) }}</td><td><strong>{{ t.status }}</strong></td>
                        <td>{{ hora(t.criadaEm) }}</td><td>{{ hora(t.atualizadaEm) }}</td>
                        <td>{{ t.versaoModelo }}</td><td>{{ acc(t.acuracia) }}</td><td>{{ t.erro || t.mensagem }}</td>
                    </tr></tbody></table>
            </template>
        </section>`
    }
});
