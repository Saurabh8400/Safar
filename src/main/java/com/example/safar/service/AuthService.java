package com.example.safar.service;

import com.example.safar.dto.request.ChangePasswordRequest;
import com.example.safar.dto.request.LoginRequest;
import com.example.safar.dto.request.RegisterRequest;
import com.example.safar.dto.request.UpdateProfileRequest;
import com.example.safar.dto.response.AuthResponse;
import com.example.safar.dto.response.UserResponse;
import com.example.safar.enums.Role;
import com.example.safar.exception.BadRequestException;
import com.example.safar.exception.UnauthorizedException;
import com.example.safar.model.*;
import com.example.safar.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int TOKEN_VALID_DAYS = 7;

    private final UserAccountRepository accountRepository;
    private final AuthTokenRepository tokenRepository;
    private final CustomerRepository customerRepository;
    private final DriverRepository driverRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (accountRepository.existsByEmail(email)) {
            throw new BadRequestException("This email is already registered. Please log in.");
        }

        String name = request.getName().trim();
        UserAccount account = UserAccount.builder()
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .build();

        if (request.getRole() == Role.RIDER) {
            if (request.getGender() == null) {
                throw new BadRequestException("Gender is required for riders");
            }
            Customer customer = Customer.builder()
                    .name(name).age(request.getAge()).emailId(email).gender(request.getGender())
                    .build();
            account.setCustomer(customerRepository.save(customer));
        } else {
            if (request.getAge() < 21) {
                throw new BadRequestException("Drivers must be at least 21 years old");
            }
            Driver driver = Driver.builder()
                    .name(name).age(request.getAge()).emailId(email)
                    .build();
            account.setDriver(driverRepository.save(driver));
        }

        UserAccount saved = accountRepository.save(account);
        return new AuthResponse(issueToken(saved), toUserResponse(saved));
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        // Same message for "no such email" and "wrong password",
        // so attackers cannot discover which emails exist.
        UserAccount account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!passwordEncoder.matches(request.getPassword(), account.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return new AuthResponse(issueToken(account), toUserResponse(account));
    }

    @Transactional(readOnly = true)
    public UserAccount authenticate(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new UnauthorizedException("Please log in to continue");
        }
        String token = authorizationHeader.substring(7).trim();

        AuthToken stored = tokenRepository.findByTokenHash(sha256(token))
                .orElseThrow(() -> new UnauthorizedException("Session expired. Please log in again."));
        if (stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("Session expired. Please log in again.");
        }
        return stored.getAccount();
    }

    @Transactional
    public void logout(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            tokenRepository.deleteByTokenHash(sha256(authorizationHeader.substring(7).trim()));
        }
    }

    // Edits the personal details of the logged-in user (email stays fixed: it is the login ID)
    @Transactional
    public UserResponse updateProfile(UserAccount account, UpdateProfileRequest request) {
        UserAccount managed = loadAccount(account);
        String name = request.getName().trim();
        managed.setName(name);

        if (managed.getRole() == Role.RIDER) {
            if (request.getGender() == null) {
                throw new BadRequestException("Gender is required for riders");
            }
            Customer customer = managed.getCustomer();
            customer.setName(name);
            customer.setAge(request.getAge());
            customer.setGender(request.getGender());
        } else {
            if (request.getAge() < 21) {
                throw new BadRequestException("Drivers must be at least 21 years old");
            }
            Driver driver = managed.getDriver();
            driver.setName(name);
            driver.setAge(request.getAge());
        }
        // Changes are saved automatically when the transaction commits
        return toUserResponse(managed);
    }

    @Transactional
    public void changePassword(UserAccount account, ChangePasswordRequest request, String authorizationHeader) {
        UserAccount managed = loadAccount(account);

        // 400 (not 401): a wrong current password must not log the user out
        if (!passwordEncoder.matches(request.getCurrentPassword(), managed.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        managed.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));

        // Keep this session, end all the others
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String currentHash = sha256(authorizationHeader.substring(7).trim());
            tokenRepository.deleteByAccount_AccountIdAndTokenHashNot(managed.getAccountId(), currentHash);
        }
    }

    private UserAccount loadAccount(UserAccount account) {
        return accountRepository.findById(account.getAccountId())
                .orElseThrow(() -> new UnauthorizedException("Please log in again"));
    }

    public UserResponse toUserResponse(UserAccount account) {
        boolean rider = account.getRole() == Role.RIDER;
        return UserResponse.builder()
                .accountId(account.getAccountId())
                .name(account.getName())
                .email(account.getEmail())
                .role(account.getRole())
                .age(rider ? account.getCustomer().getAge() : account.getDriver().getAge())
                .gender(rider ? account.getCustomer().getGender() : null)
                .build();
    }

    // A random 256-bit token is given to the user; only its hash is stored
    private String issueToken(UserAccount account) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokenRepository.save(AuthToken.builder()
                .tokenHash(sha256(token))
                .account(account)
                .expiresAt(LocalDateTime.now().plusDays(TOKEN_VALID_DAYS))
                .build());
        return token;
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
