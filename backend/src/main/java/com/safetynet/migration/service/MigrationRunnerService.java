package com.safetynet.migration.service;

import com.safetynet.migration.model.MigrationRun;
import com.safetynet.migration.model.QueryPlanResult;
import com.safetynet.migration.repository.MigrationRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MigrationRunnerService {

    private final CloneProvisioningService cloneProvisioner;
    private final QueryPlanAnalyser planAnalyser;
    private final MigrationRunRepository runRepo;

    @Async
    public void runAnalysis(MigrationRun run, String pgDumpPath, List<String> representativeQueries) {
        run.setStatus(MigrationRun.RunStatus.RUNNING);
        run.setStartedAt(Instant.now());
        runRepo.save(run);

        String containerId = null;
        try {
            // spin up clone from prod snapshot
            containerId = cloneProvisioner.provisionClone(pgDumpPath);
            String cloneHost = cloneProvisioner.getContainerHost(containerId);
            String jdbcUrl = "jdbc:postgresql://" + cloneHost + ":5432/clone";

            // capture plans BEFORE migration
            List<QueryPlanAnalyser.PlanComparison> before = capturePreMigrationPlans(jdbcUrl, representativeQueries);

            // run the actual migration against the clone
            runFlyway(jdbcUrl, run.getMigrationScript());

            // capture plans AFTER migration and compare
            List<QueryPlanResult> results = comparePostMigration(run, jdbcUrl, representativeQueries, before);
            run.setQueryPlanResults(results);

            boolean anyRegression = results.stream().anyMatch(QueryPlanResult::getRegression);
            if (anyRegression) {
                String reasons = results.stream()
                    .filter(QueryPlanResult::getRegression)
                    .map(r -> r.getQueryIdentifier() + ": cost " +
                        String.format("%.0f", r.getCostBefore()) + " → " +
                        String.format("%.0f", r.getCostAfter()) +
                        (Boolean.TRUE.equals(r.getSeqScanIntroduced()) ? " (seq scan introduced)" : ""))
                    .reduce("", (a, b) -> a + "\n" + b);
                run.setStatus(MigrationRun.RunStatus.BLOCKED);
                run.setBlockReason(reasons.strip());
                log.warn("migration BLOCKED for run {}: {}", run.getId(), reasons);
            } else {
                run.setStatus(MigrationRun.RunStatus.PASSED);
                log.info("migration PASSED for run {}", run.getId());
            }

        } catch (Exception e) {
            run.setStatus(MigrationRun.RunStatus.FAILED);
            run.setBlockReason(e.getMessage());
            log.error("migration analysis failed for run {}: {}", run.getId(), e.getMessage(), e);
        } finally {
            if (containerId != null) {
                cloneProvisioner.destroyClone(containerId);
            }
            run.setCompletedAt(Instant.now());
            runRepo.save(run);
        }
    }

    private List<QueryPlanAnalyser.PlanComparison> capturePreMigrationPlans(
        String jdbcUrl, List<String> queries
    ) throws Exception {
        List<QueryPlanAnalyser.PlanComparison> plans = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(jdbcUrl, "safetynet", "safetynet")) {
            for (int i = 0; i < queries.size(); i++) {
                String plan = planAnalyser.explainQuery(conn, queries.get(i));
                double cost = planAnalyser.extractCost(plan);
                plans.add(new QueryPlanAnalyser.PlanComparison(
                    "q" + (i + 1), plan, null, cost, 0, false, false, false
                ));
            }
        }
        return plans;
    }

    private List<QueryPlanResult> comparePostMigration(
        MigrationRun run,
        String jdbcUrl,
        List<String> queries,
        List<QueryPlanAnalyser.PlanComparison> beforePlans
    ) throws Exception {
        List<QueryPlanResult> results = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(jdbcUrl, "safetynet", "safetynet")) {
            for (int i = 0; i < queries.size(); i++) {
                var before = beforePlans.get(i);
                String planAfter = planAnalyser.explainQuery(conn, queries.get(i));
                double costAfter = planAnalyser.extractCost(planAfter);
                boolean seqScan = planAfter.contains("Seq Scan") && !before.planBefore().contains("Seq Scan");
                boolean regression = planAnalyser.isRegression(before.costBefore(), costAfter, seqScan);

                QueryPlanResult r = new QueryPlanResult();
                r.setRun(run);
                r.setQueryIdentifier(before.queryId());
                r.setPlanBefore(before.planBefore());
                r.setPlanAfter(planAfter);
                r.setCostBefore(before.costBefore());
                r.setCostAfter(costAfter);
                r.setSeqScanIntroduced(seqScan);
                r.setIndexDropped(false); // TODO: parse index usage from plans
                r.setRegression(regression);
                results.add(r);
            }
        }
        return results;
    }

    private void runFlyway(String jdbcUrl, String migrationScript) {
        Flyway flyway = Flyway.configure()
            .dataSource(jdbcUrl, "safetynet", "safetynet")
            .locations("filesystem:" + migrationScript)
            .load();
        flyway.migrate();
    }
}
