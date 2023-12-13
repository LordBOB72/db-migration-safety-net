package com.safetynet.migration.controller;

import com.safetynet.migration.model.MigrationRun;
import com.safetynet.migration.repository.MigrationRunRepository;
import com.safetynet.migration.service.MigrationRunnerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@CrossOrigin(origins = "${safetynet.cors.origin:http://localhost:5173}")
public class MigrationController {

    private final MigrationRunRepository runRepo;
    private final MigrationRunnerService runnerService;

    @GetMapping("/runs")
    public List<MigrationRun> listRuns() {
        return runRepo.findAllByOrderByStartedAtDesc();
    }

    @GetMapping("/runs/{id}")
    public ResponseEntity<MigrationRun> getRun(@PathVariable String id) {
        return runRepo.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Accepts a migration SQL file, an optional pg_dump snapshot, and a list of
     * representative queries to profile. Kicks off async analysis.
     */
    @PostMapping("/runs")
    public ResponseEntity<Map<String, String>> submitRun(
        @RequestParam("migrationScript") MultipartFile migrationScript,
        @RequestParam("pgDump") MultipartFile pgDump,
        @RequestParam("migrationTool") String migrationTool,
        @RequestParam("migrationVersion") String migrationVersion,
        @RequestParam("queries") List<String> queries,
        @RequestParam("sourceDatabase") String sourceDatabase
    ) throws Exception {
        // write uploads to temp files
        Path scriptPath = Files.createTempFile("migration-", ".sql");
        migrationScript.transferTo(scriptPath);

        Path dumpPath = Files.createTempFile("pgdump-", ".sql");
        pgDump.transferTo(dumpPath);

        MigrationRun run = new MigrationRun();
        run.setMigrationTool(migrationTool);
        run.setMigrationVersion(migrationVersion);
        run.setMigrationScript(scriptPath.toString());
        run.setSourceDatabase(sourceDatabase);
        run.setStatus(MigrationRun.RunStatus.PENDING);
        runRepo.save(run);

        runnerService.runAnalysis(run, dumpPath.toString(), queries);

        return ResponseEntity.accepted().body(Map.of("runId", run.getId()));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
