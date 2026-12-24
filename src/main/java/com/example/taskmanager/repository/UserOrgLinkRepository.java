package com.example.taskmanager.repository;

import com.example.taskmanager.model.UserOrgLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserOrgLinkRepository extends JpaRepository<UserOrgLink, Long> {
    List<UserOrgLink> findByUserIdOrderByIdAsc(Long userId);
}
