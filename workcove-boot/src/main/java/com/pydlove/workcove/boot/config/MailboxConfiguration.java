package com.pydlove.workcove.boot.config;

import com.pydlove.workcove.development.domain.port.CredentialCipher;
import com.pydlove.workcove.mail.application.MailService;
import com.pydlove.workcove.mail.application.MailContactService;
import com.pydlove.workcove.mail.domain.port.MailGateway;
import com.pydlove.workcove.mail.domain.repository.MailAccountRepository;
import com.pydlove.workcove.mail.domain.repository.MailCacheRepository;
import com.pydlove.workcove.mail.domain.repository.MailContactRepository;
import com.pydlove.workcove.mail.domain.repository.MailRuleRepository;
import com.pydlove.workcove.mail.infrastructure.JakartaMailGateway;
import com.pydlove.workcove.identity.infrastructure.mail.WorkCoveMailTls;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import javax.net.ssl.SSLSocketFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;

@Configuration
public class MailboxConfiguration {

    @Bean(name = "mailRemoteOperationTaskScheduler")
    public ThreadPoolTaskScheduler mailRemoteOperationTaskScheduler() {
        ThreadPoolTaskScheduler scheduler =
                new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("mail-remote-operation-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(15);
        return scheduler;
    }

    @Bean
    public MailGateway mailGateway(
            @Value("${workcove.mail.trust-store:${user.home}/.workcove/mail-truststore.p12}")
            String trustStorePath,
            @Value("${workcove.mail.trust-store-password:workcove-mail-trust}")
            String trustStorePassword) {
        SSLSocketFactory socketFactory = null;
        Path resolvedTrustStore = resolveTrustStore(trustStorePath);
        if (resolvedTrustStore != null) {
            socketFactory = WorkCoveMailTls.socketFactory(
                    resolvedTrustStore.toString(),
                    trustStorePassword);
        }
        return new JakartaMailGateway(true, socketFactory);
    }

    private static Path resolveTrustStore(String configuredPath) {
        if (configuredPath != null && !configuredPath.isBlank()) {
            Path configured = Path.of(configuredPath);
            if (Files.isRegularFile(configured)) {
                return configured;
            }
        }
        String userHome = System.getProperty("user.home", "");
        if (userHome.isBlank()) {
            return null;
        }
        Path shared = Path.of(
                userHome,
                ".workcove",
                "mail-truststore.p12");
        return Files.isRegularFile(shared) ? shared : null;
    }

    @Bean
    public MailService mailService(
            MailAccountRepository repository,
            MailCacheRepository cacheRepository,
            MailRuleRepository ruleRepository,
            MailGateway gateway,
            CredentialCipher credentialCipher,
            @Qualifier("clock") Clock clock) {
        return new MailService(
                repository,
                cacheRepository,
                ruleRepository,
                gateway,
                credentialCipher,
                clock);
    }

    @Bean
    public MailContactService mailContactService(
            MailContactRepository contactRepository,
            MailAccountRepository accountRepository,
            @Qualifier("clock") Clock clock) {
        return new MailContactService(
                contactRepository,
                accountRepository,
                clock);
    }
}
