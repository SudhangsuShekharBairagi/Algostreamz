package com.dsaviz.repository;

import com.dsaviz.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    @Query("select u.tokenVersion as tokenVersion, u.enabled as enabled from User u where u.id = :id")
    Optional<AuthState> findAuthStateById(@Param("id") Long id);

    interface AuthState {
        int getTokenVersion();

        boolean getEnabled();
    }
}
