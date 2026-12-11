package com.pydlove.workcove.development.domain.port;

import java.time.Duration;
import java.util.function.Consumer;

public interface RemoteDeploymentGateway {

    default Result execute(
            SshTerminalGateway.Connection connection,
            SshTerminalGateway.HostKey expectedHostKey,
            String remoteDirectory,
            String scriptFilename,
            String scriptContent,
            Duration timeout) {
        return execute(
                connection,
                expectedHostKey,
                remoteDirectory,
                scriptFilename,
                scriptContent,
                timeout,
                ignored -> {
                });
    }

    Result execute(
            SshTerminalGateway.Connection connection,
            SshTerminalGateway.HostKey expectedHostKey,
            String remoteDirectory,
            String scriptFilename,
            String scriptContent,
            Duration timeout,
            Consumer<String> outputConsumer);

    record Result(
            boolean timedOut,
            Integer exitCode,
            String output,
            SshTerminalGateway.HostKey hostKey) {
    }
}
