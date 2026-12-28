package com.example.taskmanager.repository;

import com.example.taskmanager.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);

    @Modifying
    @Transactional
    @Query("update AppUser u set u.lastLoginAt = :when where u.username = :username")
    int updateLastLoginAt(@Param("username") String username, @Param("when") LocalDateTime when);
}
