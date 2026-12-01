// Cliente HTTP do front. Toda chamada passa pelo Gateway (via nginx) com o token JWT da sessao.
window.AF = {
    abas: [],
    token: sessionStorage.getItem('af.token'),
    registrarAba(aba) {
        aba.componente = Vue.markRaw(aba.componente); // componente nao precisa ser reativo
        this.abas.push(aba);
        this.abas.sort((a, b) => a.ordem - b.ordem);
    },
    async api(metodo, caminho, corpo) {
        const cabecalhos = { 'Content-Type': 'application/json' };
        if (this.token) cabecalhos['Authorization'] = 'Bearer ' + this.token;
        const resposta = await fetch(caminho, {
            method: metodo,
            headers: cabecalhos,
            body: corpo === undefined ? undefined : JSON.stringify(corpo)
        });
        let dados = null;
        try { dados = await resposta.json(); } catch (e) { /* resposta sem corpo */ }
        if (!resposta.ok) {
            const erro = new Error((dados && (dados.erro || dados.message)) || ('HTTP ' + resposta.status));
            erro.status = resposta.status;
            erro.dados = dados;
            throw erro;
        }
        return dados;
    }
};
