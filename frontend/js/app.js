// Casca da aplicacao: login e abas. Cada aba mora no seu proprio arquivo (tab-*.js) e se registra em AF.abas.
const app = Vue.createApp({
    data() {
        return {
            sessao: null,
            email: '',
            senha: '',
            erro: '',
            carregando: false,
            abaAtual: 'cadastro',
            abas: AF.abas
        };
    },
    computed: {
        componenteAtual() {
            const aba = this.abas.find(a => a.id === this.abaAtual) || this.abas[0];
            return aba ? aba.componente : null;
        }
    },
    async mounted() {
        if (AF.token) {
            try { this.sessao = await AF.api('GET', '/api/v1/auth/eu'); }
            catch (e) { this.sair(); }
        }
    },
    methods: {
        async entrar() {
            this.erro = '';
            this.carregando = true;
            try {
                const dados = await AF.api('POST', '/api/v1/auth/login', { email: this.email, senha: this.senha });
                AF.token = dados.token;
                sessionStorage.setItem('af.token', dados.token);
                this.sessao = { email: dados.email, papel: dados.papel, alunoId: dados.alunoId };
                this.senha = '';
            } catch (e) {
                this.erro = e.status === 401 ? 'E-mail ou senha invalidos.' : 'Nao foi possivel entrar: ' + e.message;
            } finally {
                this.carregando = false;
            }
        },
        sair() {
            AF.token = null;
            sessionStorage.removeItem('af.token');
            this.sessao = null;
        }
    }
});
app.mount('#app');
