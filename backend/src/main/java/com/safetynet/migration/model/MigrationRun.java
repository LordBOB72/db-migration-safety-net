package com.safetynet.migration.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "migration_runs")
@Data
@NoArgsConstructor
public class MigrationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String migrationTool; // flyway | liquibase

    @Column(nullable = false)
    private String migrationVersion;

    @Column(nullable = false)
    private String migrationScript;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RunStatus status;

    @Column(columnDefinition = "text")
    private String blockReason;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant completedAt;

    @Column(nullable = false)
    private String sourceDatabase; // connection string (no password)

    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<QueryPlanResult> queryPlanResults;

    public enum RunStatus {
        PENDING, RUNNING, PASSED, BLOCKED, FAILED
    }
}
