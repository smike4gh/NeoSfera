package com.example.taskmanager.repository;

import com.example.taskmanager.model.Division;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DivisionRepository extends JpaRepository<Division, Long> {
    Optional<Division> findByName(String name);
}
