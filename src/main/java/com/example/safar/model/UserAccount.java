package com.example.safar.model;

import com.example.safar.enums.Role;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Login account. A RIDER account is linked to a Customer row and a DRIVER
 * account to a Driver row, so all your existing booking logic keeps working.
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
@Table(name = "user_account")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int accountId;

    private String name;

    @Column(unique = true, nullable = false)
    private String email;

    // BCrypt hash - the real password is never stored
    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    @OneToOne
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @OneToOne
    @JoinColumn(name = "driver_id")
    private Driver driver;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
