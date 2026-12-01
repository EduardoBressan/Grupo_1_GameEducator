package br.edu.facens.agent.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

// AF (RNF03): exige "Authorization: Bearer <token>" em tudo, menos /actuator. Coloca a Sessao na requisicao.
@Component
public class JwtFiltro extends OncePerRequestFilter {

    public static final String ATRIBUTO_SESSAO = "af.sessao";

    private final JwtVerificador verificador;
    private final boolean obrigatorio;

    public JwtFiltro(JwtVerificador verificador, @Value("${seguranca.jwt.obrigatorio:true}") boolean obrigatorio) {
        this.verificador = verificador;
        this.obrigatorio = obrigatorio;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!obrigatorio || request.getRequestURI().startsWith("/actuator")
                || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        String cabecalho = request.getHeader("Authorization");
        String token = (cabecalho != null && cabecalho.regionMatches(true, 0, "Bearer ", 0, 7))
                ? cabecalho.substring(7).trim() : null;
        Optional<Sessao> sessao = verificador.verificar(token);
        if (sessao.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getOutputStream().write("{\"erro\":\"Token ausente, invalido ou expirado.\"}"
                    .getBytes(StandardCharsets.UTF_8));
            return;
        }
        request.setAttribute(ATRIBUTO_SESSAO, sessao.get());
        chain.doFilter(request, response);
    }
}
