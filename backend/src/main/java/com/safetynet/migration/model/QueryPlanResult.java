package com.safetynet.migration.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "query_plan_results")
@Data
@NoArgsConstructor
public class QueryPlanResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "run_id", nullable = false)
    private MigrationRun run;

    @Column(nullable = false)
    private String queryIdentifier;

    @Column(columnDefinition = "text")
    private String planBefore;

    @Column(columnDefinition = "text")
    private String planAfter;

    // cost estimate from EXPLAIN — higher is slower
    private Double costBefore;
    private Double costAfter;

    private Boolean seqScanIntroduced;
    private Boolean indexDropped;

    @Column(nullable = false)
    private Boolean regression;
}
