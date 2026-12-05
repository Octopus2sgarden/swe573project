package org.indigenouscrafts.platform.activity;

import java.io.IOException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Error logging (#64, NFR-5.2): "if something goes wrong, where do I look?"
 * <ul>
 *   <li>Every request gets a short id. It is sent back in the X-Request-Id header and put in the
 *       MDC, so every log line written during that request carries it (see application.yml).</li>
 *   <li>A server error (5xx, or an exception nobody handled) is written as ERROR with the method,
 *       the path and the time it took; slow requests (over 2 s) as WARN.</li>
 * </ul>
 * Then: docker compose logs backend | grep ERROR, and grep the id for the whole story.
 * Runs first (HIGHEST_PRECEDENCE), so it also sees errors from the security filters.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    private static final long SLOW_MS = 2000;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        MDC.put("requestId", id);
        response.setHeader("X-Request-Id", id);
        long start = System.currentTimeMillis();
        try {
            chain.doFilter(request, response);
            long ms = System.currentTimeMillis() - start;
            if (response.getStatus() >= 500) {
                log.error("{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(), response.getStatus(), ms);
            } else if (ms > SLOW_MS) {
                log.warn("Slow request: {} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(), response.getStatus(), ms);
            }
        } catch (IOException | ServletException | RuntimeException e) {
            // Logged with the stack trace, then passed on: Spring still sends the normal error response.
            log.error("{} {} failed: {}", request.getMethod(), request.getRequestURI(), e.toString(), e);
            throw e;
        } finally {
            MDC.remove("requestId");
        }
    }
}
