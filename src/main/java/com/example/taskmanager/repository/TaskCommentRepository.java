package com.example.taskmanager.repository;

import com.example.taskmanager.model.TaskComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    List<TaskComment> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);

    long countByTaskId(Long taskId);
}
