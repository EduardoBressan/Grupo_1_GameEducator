// Pacote A (RF02/RNF01): esta aba e substituida pelo pacote correspondente. Ate la, mostra um aviso.
AF.registrarAba({
    id: 'classificacao', titulo: 'Classificacao (ML)', ordem: 2,
    componente: {
        props: ['sessao'],
        template: '<section class="cartao"><h2>Classificacao (ML)</h2><p class="ajuda">Disponivel quando o Pacote A (RF02/RNF01) entrar.</p></section>'
    }
});
