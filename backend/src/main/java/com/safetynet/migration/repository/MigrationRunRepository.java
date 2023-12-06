package com.safetynet.migration.repository;

import com.safetynet.migration.model.MigrationRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MigrationRunRepository extends JpaRepository<MigrationRun, String> {
    List<MigrationRun> findAllByOrderByStartedAtDesc();
    List<MigrationRun> findByStatus(MigrationRun.RunStatus status);
}
