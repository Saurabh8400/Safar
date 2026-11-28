package com.example.safar.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A login session. Only a SHA-256 hash of the token is stored. */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
public class AuthToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int tokenId;

    @Column(unique = true, nullable = false, length = 64)
    private String tokenHash;

    @ManyToOne
    @JoinColumn(name = "account_id")
    private UserAccount account;

    private LocalDateTime expiresAt;
}
