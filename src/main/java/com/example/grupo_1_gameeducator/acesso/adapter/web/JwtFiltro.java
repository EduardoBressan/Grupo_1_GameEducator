package com.example.grupo_1_gameeducator.acesso.adapter.web;

import com.example.grupo_1_gameeducator.acesso.AcessoApi;
import com.example.grupo_1_gameeducator.acesso.Sessao;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

// AF (RNF03): o Core tambem valida o token, mesmo atras do Gateway (defesa em profundidade).
// Desligado por padrao (seguranca.jwt.obrigatorio=false) para os testes da AC1 e do B1 seguirem iguais.
@Component
public class JwtFiltro extends OncePerRequestFilter {

    public static final String ATRIBUTO_SESSAO = "af.sessao";

    private static final List<String> PUBLICOS = List.of(
            "/api/v1/auth/login", "/actuator", "/swagger-ui", "/v3/api-docs", "/h2-console");

    private final AcessoApi acesso;
    private final boolean obrigatorio;

    public JwtFiltro(AcessoApi acesso, @Value("${seguranca.jwt.obrigatorio:false}") boolean obrigatorio) {
        this.acesso = acesso;
        this.obrigatorio = obrigatorio;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String caminho = request.getRequestURI();
        if (!obrigatorio || "OPTIONS".equalsIgnoreCase(request.getMethod()) || publico(caminho)) {
            chain.doFilter(request, response);
            return;
        }

        Optional<Sessao> sessao = acesso.validar(extrairToken(request.getHeader("Authorization")));
        if (sessao.isEmpty()) {
            negar(response, HttpServletResponse.SC_UNAUTHORIZED, "Token ausente, invalido ou expirado.");
            return;
        }
        if (!acesso.autorizado(sessao.get(), request.getMethod(), caminho)) {
            negar(response, HttpServletResponse.SC_FORBIDDEN, "Sem permissao para este recurso.");
            return;
        }
        request.setAttribute(ATRIBUTO_SESSAO, sessao.get());
        chain.doFilter(request, response);
    }

    private static boolean publico(String caminho) {
        return PUBLICOS.stream().anyMatch(caminho::startsWith);
    }

    private static String extrairToken(String cabecalho) {
        if (cabecalho != null && cabecalho.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return cabecalho.substring(7).trim();
        }
        return null;
    }

    private static void negar(HttpServletResponse response, int status, String mensagem) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(("{\"erro\":\"" + mensagem + "\"}").getBytes(StandardCharsets.UTF_8));
    }
}
