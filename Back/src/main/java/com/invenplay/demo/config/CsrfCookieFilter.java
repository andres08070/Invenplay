package com.invenplay.demo.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DeferredCsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Materializa la cookie XSRF-TOKEN cuando Spring Security difiere la
 * generación del token. Sin este filtro, un GET inicial puede devolver la
 * cabecera pero no la cookie que el frontend necesita para el siguiente
 * POST.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    private final CookieCsrfTokenRepository repositorioToken;

    public CsrfCookieFilter(CookieCsrfTokenRepository repositorioToken) {
        this.repositorioToken = repositorioToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        Object atributo = request.getAttribute(DeferredCsrfToken.class.getName());

        if (atributo instanceof DeferredCsrfToken diferido) {
            CsrfToken token = diferido.get();
            repositorioToken.saveToken(token, request, response);
        }

        filterChain.doFilter(request, response);
    }
}
