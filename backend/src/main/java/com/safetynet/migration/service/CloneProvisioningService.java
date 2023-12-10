package com.safetynet.migration.service;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateContainerResponse;
import com.github.dockerjava.api.model.*;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Duration;
import java.util.List;

/**
 * Spins up a throwaway Postgres container pre-loaded with a pg_dump snapshot
 * of production. The migration runs against this clone so we never touch prod.
 */
@Slf4j
@Service
public class CloneProvisioningService {

    @Value("${safetynet.docker.host:unix:///var/run/docker.sock}")
    private String dockerHost;

    @Value("${safetynet.postgres.image:postgres:16-alpine}")
    private String postgresImage;

    public String provisionClone(String pgDumpPath) {
        DockerClient docker = buildClient();

        // pull image if not present
        try {
            docker.pullImageCmd(postgresImage).start().awaitCompletion();
        } catch (Exception e) {
            log.warn("image pull failed, assuming it exists locally: {}", e.getMessage());
        }

        HostConfig hostConfig = HostConfig.newHostConfig()
            .withBinds(new Bind(pgDumpPath, new Volume("/docker-entrypoint-initdb.d/dump.sql")))
            .withAutoRemove(false);

        CreateContainerResponse container = docker.createContainerCmd(postgresImage)
            .withEnv(
                "POSTGRES_USER=safetynet",
                "POSTGRES_PASSWORD=safetynet",
                "POSTGRES_DB=clone"
            )
            .withHostConfig(hostConfig)
            .withLabels(java.util.Map.of("managed-by", "db-safety-net"))
            .exec();

        docker.startContainerCmd(container.getId()).exec();
        log.info("clone container started: {}", container.getId());

        // give postgres a moment to initialise
        try { Thread.sleep(3000); } catch (InterruptedException ignored) {}

        return container.getId();
    }

    public String getContainerHost(String containerId) {
        DockerClient docker = buildClient();
        var inspect = docker.inspectContainerCmd(containerId).exec();
        var networks = inspect.getNetworkSettings().getNetworks();
        if (networks != null && !networks.isEmpty()) {
            return networks.values().iterator().next().getIpAddress();
        }
        return "localhost";
    }

    public void destroyClone(String containerId) {
        DockerClient docker = buildClient();
        try {
            docker.stopContainerCmd(containerId).exec();
            docker.removeContainerCmd(containerId).exec();
            log.info("clone container removed: {}", containerId);
        } catch (Exception e) {
            log.error("failed to remove clone container {}: {}", containerId, e.getMessage());
        }
    }

    private DockerClient buildClient() {
        var config = DefaultDockerClientConfig.createDefaultConfigBuilder()
            .withDockerHost(dockerHost)
            .build();
        var transport = new ApacheDockerHttpClient.Builder()
            .dockerHost(URI.create(dockerHost))
            .maxConnections(10)
            .connectionTimeout(Duration.ofSeconds(10))
            .responseTimeout(Duration.ofSeconds(30))
            .build();
        return DockerClientImpl.getInstance(config, transport);
    }
}
