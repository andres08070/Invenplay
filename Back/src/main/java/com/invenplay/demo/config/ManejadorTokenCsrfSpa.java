package com.invenplay.demo.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.function.Supplier;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

/**
 * Variante pública del manejador SPA de Spring Security: si el token llega
 * por la cabecera X-XSRF-TOKEN se compara en claro; si llega por formulario
 * se usa el valor enmascarado (XOR). El frontend siempre usa la cabecera.
 */
public class ManejadorTokenCsrfSpa implements CsrfTokenRequestHandler {

    private final CsrfTokenRequestHandler claro =
            new CsrfTokenRequestAttributeHandler();
    private final CsrfTokenRequestHandler xor =
            new XorCsrfTokenRequestAttributeHandler();

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       Supplier<CsrfToken> token) {

        boolean tieneCabecera = request.getHeader("X-XSRF-TOKEN") != null;
        (tieneCabecera ? claro : xor).handle(request, response, token);
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request,
                                        CsrfToken token) {

        boolean tieneCabecera = request.getHeader(token.getHeaderName()) != null;
        return (tieneCabecera ? claro : xor).resolveCsrfTokenValue(request, token);
    }
}
