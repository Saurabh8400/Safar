package com.example.safar.controller;

import com.example.safar.config.AuthInterceptor;
import com.example.safar.dto.request.ChangePasswordRequest;
import com.example.safar.dto.request.LoginRequest;
import com.example.safar.dto.request.RegisterRequest;
import com.example.safar.dto.request.UpdateProfileRequest;
import com.example.safar.dto.response.AuthResponse;
import com.example.safar.dto.response.UserResponse;
import com.example.safar.model.UserAccount;
import com.example.safar.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse me(@RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return authService.toUserResponse(account);
    }

    @PutMapping("/profile")
    public UserResponse updateProfile(@Valid @RequestBody UpdateProfileRequest request,
                                      @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return authService.updateProfile(account, request);
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request,
                               @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account,
                               @RequestHeader("Authorization") String authorization) {
        authService.changePassword(account, request, authorization);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
    }
}
