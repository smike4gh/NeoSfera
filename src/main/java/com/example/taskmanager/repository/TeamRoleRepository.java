package com.example.taskmanager.repository;

import com.example.taskmanager.model.TeamRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TeamRoleRepository extends JpaRepository<TeamRole, Long> {
    Optional<TeamRole> findByName(String name);
}
