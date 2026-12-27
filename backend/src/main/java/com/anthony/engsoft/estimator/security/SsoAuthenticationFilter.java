package com.anthony.engsoft.estimator.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class SsoAuthenticationFilter extends OncePerRequestFilter {

    private final SsoTokenService tokenService;

    public SsoAuthenticationFilter(SsoTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                Authentication authentication = tokenService.authenticate(authorization.substring(7));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (IllegalArgumentException | IllegalStateException exception) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.setHeader("Cache-Control", "no-store");
                response.getWriter().write("{\"error\":\"unauthorized\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
