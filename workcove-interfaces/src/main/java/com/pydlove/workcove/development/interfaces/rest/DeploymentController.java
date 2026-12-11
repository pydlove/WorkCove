package com.pydlove.workcove.development.interfaces.rest;

import com.pydlove.workcove.development.application.DeploymentJobService;
import com.pydlove.workcove.development.application.command.DeploymentExecutionCommand;
import com.pydlove.workcove.development.interfaces.dto.DeploymentExecutionRequest;
import com.pydlove.workcove.development.interfaces.dto.DeploymentExecutionResponse;
import com.pydlove.workcove.identity.application.command.AuthService;
import com.pydlove.workcove.identity.interfaces.security.SessionCookieReader;
import com.pydlove.workcove.shared.domain.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/development/deployments")
public class DeploymentController {

    private static final String ACTION = "deploy-script";

    private final DeploymentJobService jobService;
    private final AuthService authService;
    private final SessionCookieReader sessionCookieReader;

    public DeploymentController(
            DeploymentJobService jobService,
            AuthService authService,
            SessionCookieReader sessionCookieReader) {
        this.jobService = jobService;
        this.authService = authService;
        this.sessionCookieReader = sessionCookieReader;
    }

    @PostMapping("/execute")
    public ResponseEntity<DeploymentExecutionResponse> execute(
            @RequestHeader(value = "X-WorkCove-Action", required = false)
            String action,
            @RequestBody DeploymentExecutionRequest request,
            HttpServletRequest servletRequest) {
        if (!ACTION.equals(action)) {
            throw new DomainException("不支持的部署操作");
        }
        return ResponseEntity.accepted()
                .cacheControl(CacheControl.noStore())
                .body(DeploymentExecutionResponse.from(
                        jobService.start(
                                currentUserId(servletRequest),
                                new DeploymentExecutionCommand(
                                        request.workspaceId(),
                                        request.serverId(),
                                        request.remoteDirectory(),
                                        request.scriptFilename(),
                                        request.scriptContent()))));
    }

    @GetMapping("/executions/{jobId}")
    public ResponseEntity<DeploymentExecutionResponse> execution(
            @PathVariable String jobId,
            @RequestParam String workspaceId,
            HttpServletRequest servletRequest) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(DeploymentExecutionResponse.from(
                        jobService.get(
                                currentUserId(servletRequest),
                                workspaceId,
                                jobId)));
    }

    private long currentUserId(HttpServletRequest request) {
        return authService.currentSession(
                sessionCookieReader.readToken(request)).user().id();
    }
}
