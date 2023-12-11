package com.safetynet.migration.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.*;

/**
 * Runs EXPLAIN on a representative set of queries before and after the migration
 * and compares query plans for regressions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueryPlanAnalyser {

    // cost increase beyond this factor is flagged as a regression
    private static final double COST_REGRESSION_THRESHOLD = 1.5;

    public record PlanComparison(
        String queryId,
        String planBefore,
        String planAfter,
        double costBefore,
        double costAfter,
        boolean seqScanIntroduced,
        boolean indexDropped,
        boolean regression
    ) {}

    public List<PlanComparison> compare(
        String jdbcUrl,
        List<String> representativeQueries
    ) {
        List<PlanComparison> results = new ArrayList<>();

        try (Connection conn = DriverManager.getConnection(jdbcUrl, "safetynet", "safetynet")) {
            for (int i = 0; i < representativeQueries.size(); i++) {
                String query = representativeQueries.get(i);
                String queryId = "q" + (i + 1);

                // before plan is captured before calling this method — here we just re-explain after
                String planAfter = explainQuery(conn, query);
                double costAfter = extractCost(planAfter);
                boolean seqScan = planAfter.contains("Seq Scan");

                results.add(new PlanComparison(
                    queryId,
                    null,     // caller supplies planBefore
                    planAfter,
                    0,
                    costAfter,
                    seqScan,
                    false,
                    false     // regression determined by caller with planBefore
                ));
            }
        } catch (Exception e) {
            log.error("query plan analysis failed: {}", e.getMessage(), e);
        }

        return results;
    }

    public String explainQuery(Connection conn, String query) throws Exception {
        StringBuilder plan = new StringBuilder();
        try (var stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("EXPLAIN (FORMAT TEXT) " + query)) {
            while (rs.next()) {
                plan.append(rs.getString(1)).append("\n");
            }
        }
        return plan.toString();
    }

    public double extractCost(String plan) {
        // parse "cost=X..Y" from EXPLAIN output — take the total (Y)
        int idx = plan.indexOf("cost=");
        if (idx == -1) return 0;
        String sub = plan.substring(idx + 5);
        String[] parts = sub.split("\\.\\.");
        if (parts.length < 2) return 0;
        try {
            return Double.parseDouble(parts[1].split("\\s")[0]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public boolean isRegression(double costBefore, double costAfter, boolean seqScanIntroduced) {
        if (seqScanIntroduced) return true;
        if (costBefore == 0) return false;
        return (costAfter / costBefore) > COST_REGRESSION_THRESHOLD;
    }
}
