// Pacote B (RF05/RNF02): esta aba e substituida pelo pacote correspondente. Ate la, mostra um aviso.
AF.registrarAba({
    id: 'treinamento', titulo: 'Treinamento de modelos', ordem: 3,
    componente: {
        props: ['sessao'],
        template: '<section class="cartao"><h2>Treinamento de modelos</h2><p class="ajuda">Disponivel quando o Pacote B (RF05/RNF02) entrar.</p></section>'
    }
});
