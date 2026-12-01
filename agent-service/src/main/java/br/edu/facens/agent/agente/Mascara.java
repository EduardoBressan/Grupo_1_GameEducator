package br.edu.facens.agent.agente;

// RNF03: mascara dado pessoal antes de registrar no log de auditoria.
// O log precisa permitir rastrear quem fez o que, nao expor a base de e-mails de quem gera o log.
public final class Mascara {

    private Mascara() {
    }

    // ana.souza@empresa.com -> a********@empresa.com
    public static String email(String email) {
        if (email == null || email.isBlank()) {
            return "(sem e-mail)";
        }
        int arroba = email.indexOf('@');
        if (arroba <= 0) {
            return primeiraLetraMais(email);
        }
        String usuario = email.substring(0, arroba);
        return usuario.charAt(0) + "*".repeat(Math.max(1, usuario.length() - 1)) + email.substring(arroba);
    }

    // Texto livre do usuario: NADA do conteudo vai para o log, so o tamanho.
    // Um prefixo, por curto que fosse, ainda revelaria o assunto da maioria das perguntas.
    public static String tamanhoDeTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return "texto vazio";
        }
        return "texto de " + texto.replaceAll("\\s+", " ").trim().length() + " caracteres (conteudo nao registrado)";
    }

    private static String primeiraLetraMais(String valor) {
        return valor.charAt(0) + "*".repeat(Math.max(1, valor.length() - 1));
    }
}
