// Pacote C (RF03/RNF04): esta aba e substituida pelo pacote correspondente. Ate la, mostra um aviso.
AF.registrarAba({
    id: 'recomendacao', titulo: 'Recomendacao (RAG)', ordem: 4,
    componente: {
        props: ['sessao'],
        template: '<section class="cartao"><h2>Recomendacao (RAG)</h2><p class="ajuda">Disponivel quando o Pacote C (RF03/RNF04) entrar.</p></section>'
    }
});
