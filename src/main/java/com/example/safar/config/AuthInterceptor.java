package com.example.safar.config;

import com.example.safar.model.UserAccount;
import com.example.safar.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Runs before every protected request: reads "Authorization: Bearer <token>",
 * finds the logged-in account and hands it to the controller.
 * If the token is missing or invalid, UnauthorizedException (HTTP 401) is thrown.
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ACCOUNT_ATTRIBUTE = "account";

    private final AuthService authService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        UserAccount account = authService.authenticate(request.getHeader("Authorization"));
        request.setAttribute(ACCOUNT_ATTRIBUTE, account);
        return true;
    }
}
