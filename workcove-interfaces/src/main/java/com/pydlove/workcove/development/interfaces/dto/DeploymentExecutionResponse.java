package com.pydlove.workcove.development.interfaces.dto;

import com.pydlove.workcove.development.application.DeploymentJobService;
import com.pydlove.workcove.development.domain.model.DeploymentExecutionStatus;

import java.time.Instant;

public record DeploymentExecutionResponse(
        String jobId,
        DeploymentExecutionStatus status,
        Integer exitCode,
        String summary,
        String output,
        Instant startedAt,
        Instant finishedAt) {

    public static DeploymentExecutionResponse from(
            DeploymentJobService.Snapshot result) {
        return new DeploymentExecutionResponse(
                result.jobId(),
                result.status(),
                result.exitCode(),
                result.summary(),
                result.output(),
                result.startedAt(),
                result.finishedAt());
    }
}
