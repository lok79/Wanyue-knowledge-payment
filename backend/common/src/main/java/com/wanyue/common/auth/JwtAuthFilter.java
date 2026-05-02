package com.wanyue.common.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.TokenRepository;
import com.wanyue.common.web.RequestIdHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(prefix = "wanyue.auth-filter", name = "enabled", havingValue = "true", matchIfMissing = true)
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final TokenRepository tokenRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, TokenRepository tokenRepository, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.tokenRepository = tokenRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        boolean hasBearerToken = authorization != null && authorization.startsWith("Bearer ");
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        if (path.equals("/api/auth/v1/logout") || path.equals("/api/auth/v1/password/change")) {
            return false;
        }
        return path.startsWith("/api/auth/v1/")
                || (path.startsWith("/api/course/v1/") && !hasBearerToken)
                || (path.startsWith("/api/live/v1/") && !hasBearerToken)
                || path.startsWith("/ws/")
                || (path.equals("/api/review/v1/list") && "GET".equalsIgnoreCase(method))
                || path.startsWith("/api/news/v1/")
                || path.startsWith("/api/pay/v1/callback/")
                || path.startsWith("/actuator/")
                || path.equals("/health")
                || path.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization == null || !authorization.startsWith("Bearer ")) {
                throw AppException.unauthorized(ErrorCodes.AUTH_REQUIRED, "请先登录");
            }
            String token = authorization.substring(7);
            UserPrincipal principal = jwtService.verifyAccessToken(token);
            if (!tokenRepository.existsActiveAccessToken(principal.userId(), token)) {
                throw AppException.unauthorized(ErrorCodes.TOKEN_INVALID, "登录状态已失效，请重新登录");
            }
            AuthContext.set(principal);
            filterChain.doFilter(request, response);
        } catch (AppException ex) {
            response.setStatus(ex.status().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(ex.code(), ex.getMessage())));
        } finally {
            AuthContext.clear();
            RequestIdHolder.clear();
        }
    }
}
