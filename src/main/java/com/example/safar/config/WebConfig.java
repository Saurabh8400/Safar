package com.example.safar.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    // Public: /auth/register, /auth/login, /location/all and the web page itself.
    // Everything listed here needs a valid login token.
    // If you add a new private API prefix, add it to this list.
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/auth/me", "/auth/logout", "/auth/profile", "/auth/password",
                        "/booking/**", "/cab/**", "/voice/**", "/ride/**");
    }
}
