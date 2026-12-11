package tn.health.auth.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Slf4j
public class AuditLoginInterceptor implements HandlerInterceptor {

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        if ("/auth/logout".equals(request.getRequestURI())
                && response.getStatus() >= 200 && response.getStatus() < 300) {
            log.info("audit.auth.logout.at={}", java.time.Instant.now());
        }
    }
}
