// Pacote D (RF04/RNF03): esta aba e substituida pelo pacote correspondente. Ate la, mostra um aviso.
AF.registrarAba({
    id: 'agente', titulo: 'Agente de IA', ordem: 5,
    componente: {
        props: ['sessao'],
        template: '<section class="cartao"><h2>Agente de IA</h2><p class="ajuda">Disponivel quando o Pacote D (RF04/RNF03) entrar.</p></section>'
    }
});
