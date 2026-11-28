package com.example.safar.repository;

import com.example.safar.model.AuthToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AuthTokenRepository extends JpaRepository<AuthToken, Integer> {

    Optional<AuthToken> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);

    // Used after a password change: end every other session of that account
    void deleteByAccount_AccountIdAndTokenHashNot(int accountId, String tokenHash);
}
