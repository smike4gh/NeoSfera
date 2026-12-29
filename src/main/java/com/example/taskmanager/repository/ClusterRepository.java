package com.example.taskmanager.repository;

import com.example.taskmanager.model.Cluster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClusterRepository extends JpaRepository<Cluster, Long> {
    Optional<Cluster> findByName(String name);

    @Query("select c from Cluster c where c.name = :name and c.stream.id = :streamId")
    Optional<Cluster> findByNameAndStreamId(@Param("name") String name, @Param("streamId") Long streamId);
}
