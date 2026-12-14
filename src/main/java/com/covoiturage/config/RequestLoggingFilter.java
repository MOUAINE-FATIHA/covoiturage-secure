package com.covoiturage.config;

import com.covoiturage.security.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        long start = System.currentTimeMillis();
        try {
            MDC.put("endpoint", request.getMethod() + " " + request.getRequestURI());
            MDC.put("environnement", System.getProperty("spring.profiles.active", "local"));
            filterChain.doFilter(request, response);
        } finally {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
                MDC.put("utilisateur", user.email());
                MDC.put("role", user.role().name());
            } else {
                MDC.put("utilisateur", "anonymous");
                MDC.put("role", "NONE");
            }
            MDC.put("statutHttp", String.valueOf(response.getStatus()));
            long duration = System.currentTimeMillis() - start;
            log.info("event=api_request endpoint={} statutHttp={} utilisateur={} role={} dureeMs={}",
                    request.getMethod() + " " + request.getRequestURI(),
                    response.getStatus(),
                    MDC.get("utilisateur"),
                    MDC.get("role"),
                    duration);
            MDC.clear();
        }
    }
}
