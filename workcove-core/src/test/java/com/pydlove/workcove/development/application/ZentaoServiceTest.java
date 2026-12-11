package com.pydlove.workcove.development.application;

import com.pydlove.workcove.development.application.query.ZentaoSyncResult;
import com.pydlove.workcove.development.application.query.ZentaoBugView;
import com.pydlove.workcove.development.application.command.ZentaoBuildCreateCommand;
import com.pydlove.workcove.development.application.command.ZentaoResolveCommand;
import com.pydlove.workcove.development.application.command.ZentaoTestAttachment;
import com.pydlove.workcove.development.application.command.ZentaoTestTaskCreateCommand;
import com.pydlove.workcove.development.domain.model.ZentaoBug;
import com.pydlove.workcove.development.domain.model.ZentaoBuild;
import com.pydlove.workcove.development.domain.model.ZentaoBuildBugManualVerification;
import com.pydlove.workcove.development.domain.model.ZentaoConnection;
import com.pydlove.workcove.development.domain.model.ZentaoStory;
import com.pydlove.workcove.development.domain.port.CredentialCipher;
import com.pydlove.workcove.development.domain.port.ZentaoGateway;
import com.pydlove.workcove.development.domain.repository.ZentaoRepository;
import com.pydlove.workcove.shared.domain.DomainException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZentaoServiceTest {

    private static final long OWNER_ID = 10L;
    private static final String WORKSPACE_ID = "default";
    private static final Instant NOW =
            Instant.parse("2026-10-27T00:00:00Z");

    private final InMemoryRepository repository =
            new InMemoryRepository();
    private final FakeGateway gateway = new FakeGateway();
    private final ZentaoService service = new ZentaoService(
            repository,
            new PassThroughCipher(),
            gateway,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void synchronizesOnlySelectedProjects() {
        repository.connection = connection(List.of("1448"));

        ZentaoSyncResult result = service.sync(OWNER_ID, WORKSPACE_ID);

        assertEquals(1, result.projects());
        assertEquals(1, result.bugs());
        assertEquals(1, result.stories());
        assertEquals(1, result.builds());
        assertEquals(List.of("1448"), gateway.loadedProjectIds);
        assertEquals("1448", repository.bugs.get(0).projectId());
        assertEquals("AI 安全网关", repository.bugs.get(0).projectName());
        assertEquals("panyong", repository.bugs.get(0).resolvedBy());
        assertEquals("v3.0.2-R100", repository.builds.get(0).name());
        assertEquals(
                List.of("1024"),
                repository.builds.get(0).bugIds());
        assertEquals(1, service.builds(OWNER_ID, WORKSPACE_ID).size());
        assertEquals(
                "【功能测试】需求同步",
                service.stories(OWNER_ID, WORKSPACE_ID)
                        .get(0).title());
        assertEquals(
                List.of("1024"),
                service.builds(OWNER_ID, WORKSPACE_ID)
                        .get(0).bugIds());
        assertEquals(
                List.of("1024"),
                service.buildBugs(
                        OWNER_ID,
                        WORKSPACE_ID,
                        repository.builds.get(0).id())
                        .stream()
                        .map(ZentaoBugView::remoteId)
                        .toList());
    }

    @Test
    void listsBugsWhereTheUserIsCreatorAssigneeOrResolver() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bugWithPeople("yong", "other", "other"));
        repository.bugs.add(bugWithPeople("other", "yong", "other"));
        repository.bugs.add(bugWithPeople("other", "other", "yong"));
        repository.bugs.add(bugWithPeople("other", "other", "other"));

        assertEquals(3, service.bugs(OWNER_ID, WORKSPACE_ID).size());
    }

    @Test
    void requiresAtLeastOneSelectedProject() {
        repository.connection = connection(List.of());

        assertThrows(
                DomainException.class,
                () -> service.sync(OWNER_ID, WORKSPACE_ID));
    }

    @Test
    void skipsClosedProjects() {
        repository.connection = connection(List.of("9999"));

        assertThrows(
                DomainException.class,
                () -> service.sync(OWNER_ID, WORKSPACE_ID));
        assertTrue(gateway.loadedProjectIds.isEmpty());
    }

    @Test
    void deletesBugsOnlyFromTheLocalProduct() {
        repository.connection = connection(List.of("1448"));
        service.sync(OWNER_ID, WORKSPACE_ID);
        ZentaoBug synced = repository.bugs.get(0);

        service.deleteBug(OWNER_ID, WORKSPACE_ID, synced.id());

        assertTrue(repository.bugs.get(0).localDeleted());
        assertTrue(service.bugs(OWNER_ID, WORKSPACE_ID).isEmpty());
    }

    @Test
    void restoresLocallyDeletedBugWhenItStillExistsInZentao() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(true));

        ZentaoSyncResult result = service.sync(OWNER_ID, WORKSPACE_ID);

        assertEquals(1, result.bugs());
        assertFalse(repository.bugs.get(0).localDeleted());
        assertEquals(1, service.bugs(OWNER_ID, WORKSPACE_ID).size());
    }

    @Test
    void keepsFixCompletedWhenSynchronizingAgain() {
        repository.connection = connection(List.of("1448"));
        service.sync(OWNER_ID, WORKSPACE_ID);
        ZentaoBug synced = repository.bugs.get(0);

        service.completeFix(
                OWNER_ID,
                WORKSPACE_ID,
                synced.id(),
                "修复同步状态竞争",
                "并发同步覆盖了本地状态");
        service.sync(OWNER_ID, WORKSPACE_ID);

        assertEquals(
                "fix_completed",
                repository.bugs.get(0).platformStatus());
        assertEquals("active", repository.bugs.get(0).status());
        assertEquals("修复同步状态竞争", repository.bugs.get(0).solutionText());
        assertEquals("并发同步覆盖了本地状态", repository.bugs.get(0).reasonText());
        assertEquals(
                "fix_completed",
                service.bugs(OWNER_ID, WORKSPACE_ID)
                        .get(0).platformStatus());
    }

    @Test
    void marksRemotelyResolvedBugAsVerifiedOnSync() {
        repository.connection = connection(List.of("1448"));
        gateway.remoteBugStatus = "resolved";

        service.sync(OWNER_ID, WORKSPACE_ID);

        ZentaoBug synced = repository.bugs.get(0);
        assertEquals("verified_resolved", synced.platformStatus());
        assertEquals("passed", synced.verificationStatus());
        assertEquals("bug", synced.verificationVerdict());
        assertEquals("fixed", synced.resolution());
        assertTrue(synced.verificationCompletedAt() != null);
    }

    @Test
    void completesVerifiedBugOnlyOnThePlatform() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());

        var resolved = service.markVerifiedResolved(
                OWNER_ID,
                WORKSPACE_ID,
                1L);

        assertEquals("verified_completed", resolved.platformStatus());
        assertEquals("active", resolved.status());
        assertEquals("", gateway.resolvedBugId);
        assertEquals(
                "verified_completed",
                repository.bugs.get(0).platformStatus());
    }

    @Test
    void keepsPlatformCompletionWhenZentaoIsStillActiveOnSync() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());
        service.markVerifiedResolved(OWNER_ID, WORKSPACE_ID, 1L);

        service.sync(OWNER_ID, WORKSPACE_ID);

        assertEquals(
                "verified_completed",
                repository.bugs.get(0).platformStatus());
        assertEquals("active", repository.bugs.get(0).status());
        assertEquals("", gateway.resolvedBugId);
    }

    @Test
    void confirmsBugThroughZentaoAndUpdatesLocalState() {
        repository.connection = connection(List.of("1448"));
        service.sync(OWNER_ID, WORKSPACE_ID);
        ZentaoBug synced = repository.bugs.get(0);

        var confirmed = service.confirm(
                OWNER_ID,
                WORKSPACE_ID,
                synced.id());

        assertTrue(confirmed.confirmed());
        assertTrue(repository.bugs.get(0).confirmed());
        assertEquals("1024", gateway.confirmedBugId);
        assertEquals("yong", gateway.confirmedAssignedTo);
    }

    @Test
    void requiresSolutionAndReasonForLocalResolution() {
        repository.connection = connection(List.of("1448"));
        service.sync(OWNER_ID, WORKSPACE_ID);
        ZentaoBug synced = repository.bugs.get(0);

        assertThrows(
                DomainException.class,
                () -> service.resolveLocally(
                        OWNER_ID,
                        WORKSPACE_ID,
                        synced.id(),
                        "",
                        "缺少解决方案"));
        assertThrows(
                DomainException.class,
                () -> service.resolveLocally(
                        OWNER_ID,
                        WORKSPACE_ID,
                        synced.id(),
                        "已修复",
                        ""));
    }

    @Test
    void uploadsFixCommentWithoutResolvingTheZentaoBug() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        var completed = service.completeFix(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "修复聚合详情样式",
                "客户端 IP 被错误套用了链接样式");
        var published = service.publishSolutionComment(
                OWNER_ID,
                WORKSPACE_ID,
                1L);

        assertEquals("fix_completed", completed.platformStatus());
        assertEquals("pending_verification", published.platformStatus());
        assertTrue(published.solutionCommentAt() != null);
        assertTrue(gateway.commentedText.contains("尚未验证"));
        assertEquals("", gateway.resolvedBugId);
        assertEquals("active", repository.bugs.get(0).status());
    }

    @Test
    void recordsFailedAndBlockedVerificationWithoutResolving() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        var failed = service.recordVerification(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "failed");
        repository.bugs.clear();
        repository.bugs.add(bug(false));
        var blocked = service.recordVerification(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "blocked");

        assertEquals("verification_failed", failed.platformStatus());
        assertEquals("failed", failed.verificationStatus());
        assertEquals("verification_blocked", blocked.platformStatus());
        assertEquals("blocked", blocked.verificationStatus());
        assertEquals("", gateway.resolvedBugId);
        assertEquals("active", repository.bugs.get(0).status());
    }

    @Test
    void allowsBlockedVerificationToBeRetriedAfterTheEnvironmentRecovers() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        var blocked = service.recordVerification(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "blocked");
        var passed = service.recordVerification(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "passed");

        assertEquals("verification_blocked", blocked.platformStatus());
        assertEquals("pending_verification", passed.platformStatus());
        assertEquals("passed", passed.verificationStatus());
    }

    @Test
    void refusesToResolveAFixedBugBeforeVerification() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        assertThrows(
                DomainException.class,
                () -> service.resolve(
                        OWNER_ID,
                        WORKSPACE_ID,
                        1L,
                        new ZentaoResolveCommand(
                                "fixed",
                                "已修复",
                                "根因明确")));
        assertEquals("", gateway.resolvedBugId);
    }

    @Test
    void assignsResolvedBugToItsCreatorForVerification() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());
        repository.builds.add(build(
                "501",
                "V3.0.2-R100",
                List.of("1024")));

        var resolved = service.resolve(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                new ZentaoResolveCommand(
                        "fixed",
                        "已修复",
                        "根因明确"));

        assertEquals("verified_resolved", resolved.platformStatus());
        assertEquals("qa", gateway.resolvedAssignedTo);
    }

    @Test
    void refusesToWriteResolvedBeforeTheBugIsLinkedToABuild() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());

        DomainException error = assertThrows(
                DomainException.class,
                () -> service.resolve(
                        OWNER_ID,
                        WORKSPACE_ID,
                        1L,
                        new ZentaoResolveCommand(
                                "fixed",
                                "已修复",
                                "根因明确")));

        assertTrue(error.getMessage().contains("请先关联构建"));
        assertEquals("", gateway.resolvedBugId);
    }

    @Test
    void marksNotBugWithANonFixResolutionAndTextEvidence() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        var updated = service.markNotBug(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "bydesign",
                "产品设计允许客户端 IP 以普通文本展示，不属于缺陷。");

        assertEquals("not_bug_resolved", updated.platformStatus());
        assertTrue(gateway.commentedText.contains("验证结论：非 Bug"));
        assertEquals("bydesign", gateway.resolvedResolution);
        assertEquals("qa", gateway.resolvedAssignedTo);
        assertEquals("not_bug", updated.verificationVerdict());
        assertEquals("resolved", repository.bugs.get(0).status());
    }

    @Test
    void loadsBugMediaOnlyFromTheConfiguredConnection() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        var media = service.media(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "file-read-1.png");

        assertEquals("image/png", media.contentType());
        assertEquals("file-read-1.png", gateway.mediaSource);
        assertThrows(
                DomainException.class,
                () -> service.media(
                        OWNER_ID,
                        "another-workspace",
                        1L,
                        "file-read-1.png"));
    }

    @Test
    void createsBuildWithTheSelectedProjectContext() {
        repository.connection = connection(List.of("1448"));

        var created = service.createBuild(
                OWNER_ID,
                WORKSPACE_ID,
                new ZentaoBuildCreateCommand(
                        "1448",
                        "1455",
                        "1",
                        "127",
                        "V3.0.2_R100B003",
                        "yong",
                        "2026-10-29",
                        "https://example.com/build.tar.gz"));

        assertEquals("900", created.remoteId());
        assertEquals("V3.0.2_R100B003", created.name());
        assertEquals("1455", gateway.createdBuild.executionId());
        assertEquals("127", gateway.createdBuild.systemId());
    }

    @Test
    void loadsBuildAndTestTaskOptionsFromTheConfiguredProject() {
        repository.connection = connection(List.of("1448"));

        var buildOptions = service.buildOptions(
                OWNER_ID,
                WORKSPACE_ID);
        var systems = service.systems(
                OWNER_ID,
                WORKSPACE_ID,
                "1");
        var testTaskOptions = service.testTaskOptions(
                OWNER_ID,
                WORKSPACE_ID,
                "1");

        assertEquals("1455", buildOptions.executions().get(0).id());
        assertEquals("1", buildOptions.executions().get(0).productId());
        assertTrue(buildOptions.products().stream().anyMatch(
                product -> product.id().equals("1")
                        && product.name().equals("AI 安全网关产品")));
        assertEquals("yong", buildOptions.users().get(0).account());
        assertEquals("127", systems.get(0).id());
        assertEquals("42", testTaskOptions.reports().get(0).id());
    }

    @Test
    void createsTestTaskFromTheSyncedBuildContext() {
        repository.connection = connection(List.of("1448"));
        service.sync(OWNER_ID, WORKSPACE_ID);

        var created = service.createTestTask(
                OWNER_ID,
                WORKSPACE_ID,
                repository.builds.get(0).id(),
                new ZentaoTestTaskCreateCommand(
                        List.of("system"),
                        "yong",
                        List.of("qa", "pm"),
                        "wait",
                        "2026-10-29",
                        "2026-11-05",
                        "42",
                        "V3.0.2_R100B002 系统测试"));

        assertEquals("901", created.remoteId());
        assertEquals("1448", gateway.createdTestTask.projectId());
        assertEquals("1448", gateway.createdTestTask.executionId());
        assertEquals("1", gateway.createdTestTask.productId());
        assertEquals("501", gateway.createdTestTask.buildId());
        assertEquals("qa,pm", gateway.createdTestTask.members());
    }

    @Test
    void pushingBuildResolvesCompletedBugAndAssignsItsCreator() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());
        ZentaoBuild localBuild = repository.saveBuild(build(
                "501",
                "V3.0.2-R100",
                List.of()));
        service.markVerifiedResolved(OWNER_ID, WORKSPACE_ID, 1L);

        var pushed = service.pushBuild(
                OWNER_ID,
                WORKSPACE_ID,
                localBuild.id(),
                List.of(repository.bugs.get(0).id()));

        assertEquals("501", pushed.remoteBuildId());
        assertEquals(List.of("1024"), pushed.remoteBugIds());
        assertEquals("501", gateway.linkedBuildId);
        assertEquals(List.of("1024"), gateway.linkedBugIds);
        assertEquals("1024", gateway.resolvedBugId);
        assertEquals("qa", gateway.resolvedAssignedTo);
        assertEquals(
                List.of("1024"),
                repository.builds.get(0).bugIds());
        assertEquals("verified_resolved",
                repository.bugs.get(0).platformStatus());
        assertEquals("resolved", repository.bugs.get(0).status());
        assertEquals("qa", repository.bugs.get(0).assignedTo());
        assertEquals("yong", repository.bugs.get(0).resolvedBy());
    }

    @Test
    void rejectsLinkingABugThatAlreadyBelongsToAnotherBuild() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());
        repository.saveBuild(build(
                "501",
                "V3.0.2-R100",
                List.of("1024")));
        service.markVerifiedResolved(OWNER_ID, WORKSPACE_ID, 1L);
        ZentaoBuild target = repository.saveBuild(build(
                "502",
                "V3.0.2_R100B003",
                List.of()));

        DomainException error = assertThrows(
                DomainException.class,
                () -> service.pushBuild(
                        OWNER_ID,
                        WORKSPACE_ID,
                        target.id(),
                        List.of(repository.bugs.get(0).id())));

        assertTrue(error.getMessage().contains("已关联构建"));
        assertEquals("", gateway.linkedBuildId);
    }

    @Test
    void resolvesBuildBugConflictByKeepingTheSelectedBuild() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(pendingVerifiedBug());
        ZentaoBuild source = repository.saveBuild(build(
                "501",
                "V3.0.2-R100",
                List.of("1024")));
        service.markVerifiedResolved(OWNER_ID, WORKSPACE_ID, 1L);
        ZentaoBuild target = repository.saveBuild(build(
                "502",
                "V3.0.2_R100B003",
                List.of()));

        var result = service.resolveBuildBugConflict(
                OWNER_ID,
                WORKSPACE_ID,
                target.id(),
                repository.bugs.get(0).id());

        assertEquals("502", result.remoteBuildId());
        assertEquals(List.of(source.remoteId()),
                result.removedRemoteBuildIds());
        assertEquals("502", gateway.linkedBuildId);
        assertEquals("501", gateway.unlinkedBuildId);
        assertEquals("1024", gateway.resolvedBugId);
        assertEquals("qa", gateway.resolvedAssignedTo);
        assertTrue(repository.findBuilds(OWNER_ID, WORKSPACE_ID)
                .stream()
                .filter(item -> item.remoteId().equals("501"))
                .findFirst()
                .orElseThrow()
                .bugIds()
                .isEmpty());
        assertEquals(
                List.of("1024"),
                repository.findBuilds(OWNER_ID, WORKSPACE_ID)
                        .stream()
                        .filter(item -> item.remoteId().equals("502"))
                        .findFirst()
                        .orElseThrow()
                        .bugIds());
    }

    @Test
    void marksBuildBugManualVerificationPassedAndScopesItToBuild() {
        repository.connection = connection(List.of("1448"));
        service.sync(OWNER_ID, WORKSPACE_ID);
        ZentaoBuild build = repository.builds.get(0);
        ZentaoBug bug = repository.bugs.get(0);

        var result = service.markBuildBugManualVerificationPassed(
                OWNER_ID,
                WORKSPACE_ID,
                build.id(),
                bug.id());

        assertEquals(build.remoteId(), result.remoteBuildId());
        assertEquals("1024", result.remoteBugId());
        assertEquals(NOW, result.passedAt());
        assertEquals(1, service.buildBugManualVerifications(
                OWNER_ID,
                WORKSPACE_ID,
                build.id()).size());

        service.sync(OWNER_ID, WORKSPACE_ID);
        ZentaoBuild refreshed = repository.builds.get(0);
        assertEquals(1, service.buildBugManualVerifications(
                OWNER_ID,
                WORKSPACE_ID,
                refreshed.id()).size());

        ZentaoBuild unrelated = repository.saveBuild(build(
                "999",
                "无关联 Bug 构建",
                List.of()));
        assertThrows(
                DomainException.class,
                () -> service.markBuildBugManualVerificationPassed(
                        OWNER_ID,
                        WORKSPACE_ID,
                        unrelated.id(),
                        bug.id()));
    }

    @Test
    void commentsPassedCodexTestResultOnTheBug() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        var result = service.commentTestResult(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "run-20261029-001",
                "研发环境；系统版本 V3.0.2；macOS 15.1；"
                        + "WorkCove Browser MCP 内置 Chromium；"
                        + "本地分支 feature/test；提交 a4bbb3a",
                "打开风险告警页，上下条切换正常。\n"
                        + "截图位于 /Users/panyong/Library/evidence/bug-fixed.png\n"
                        + "- `bug-fixed.png`\n"
                        + "使用 JDK 17 执行 Maven 测试，BUILD SUCCESS。\n"
                        + "当前状态：未修改 Bug 状态，未提交，未 push。",
                List.of(new ZentaoTestAttachment(
                        "bug-fixed.png",
                        "image/png",
                        new byte[] {1, 2, 3})));

        assertFalse(result.alreadyExists());
        assertTrue(result.screenshotsUploaded());
        assertEquals(
                "verified_completed",
                result.bug().platformStatus());
        assertEquals("1024", gateway.commentedBugId);
        assertTrue(gateway.commentedText.contains(
                "测试结论：通过"));
        assertTrue(gateway.commentedText.contains("测试环境：研发环境"));
        assertTrue(gateway.commentedText.contains(
                "打开风险告警页，上下条切换正常。"));
        assertTrue(gateway.commentedText.contains(
                "<img src=\"http://zentao.example.com/file-read-1.png\""));
        assertTrue(gateway.commentedText.contains(
                "alt=\"验证截图 1\""));
        assertFalse(gateway.commentedText.contains(
                "- bug-fixed.png"));
        assertFalse(gateway.commentedText.contains("/Users/panyong"));
        assertFalse(gateway.commentedText.contains("JDK 17"));
        assertFalse(gateway.commentedText.contains("BUILD SUCCESS"));
        assertFalse(gateway.commentedText.contains("本地分支"));
        assertFalse(gateway.commentedText.contains("未 push"));
        assertFalse(gateway.commentedText.contains(
                "由 8小时工作台自动回写"));
        assertTrue(gateway.commentedText.contains(
                "[WorkCove-Codex-Test:run-20261029-001]"));
        assertFalse(gateway.commentedText.contains(
                "<!-- [WorkCove-Codex-Test:run-20261029-001] -->"));
        assertEquals(1, gateway.uploadedFiles.size());
        assertEquals("bug-fixed.png", gateway.uploadedFiles.get(0).filename());
        assertEquals(
                "[WorkCove-Codex-Test:run-20261029-001]",
                gateway.commentMarker);
        assertEquals("", gateway.resolvedBugId);
        assertEquals("active", result.bug().status());
        assertTrue(gateway.commentedText.contains("测试结论：通过"));
        assertTrue(result.bug().verificationCommentAt() != null);
        assertEquals(null, result.bug().resolutionAt());
    }

    @Test
    void refusesManualResolutionBeforeVerificationEvidenceIsUploaded() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));

        assertThrows(
                DomainException.class,
                () -> service.markVerifiedResolved(
                        OWNER_ID,
                        WORKSPACE_ID,
                        1L));
        assertEquals("", gateway.resolvedBugId);
    }

    @Test
    void skipsWritesWhenCommentAndScreenshotMarkersAlreadyExist() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(bug(false));
        gateway.existingMarkers.add(
                "[WorkCove-Codex-Test:run-20261029-001]");
        gateway.existingMarkers.add(
                "[WorkCove-Codex-Test-Images:run-20261029-001]");

        var result = service.commentTestResult(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "run-20261029-001",
                "研发环境 · Chrome 141",
                "打开风险告警页，上下条切换正常。",
                List.of(new ZentaoTestAttachment(
                        "bug-fixed.png",
                        "image/png",
                        new byte[] {1, 2, 3})));

        assertTrue(result.alreadyExists());
        assertFalse(result.screenshotsUploaded());
        assertEquals(
                "verified_completed",
                result.bug().platformStatus());
        assertTrue(gateway.uploadedFiles.isEmpty());
        assertEquals("", gateway.commentedText);
        assertEquals("", gateway.resolvedBugId);
    }

    @Test
    void supplementsScreenshotsForLegacyCompletedTestComment() {
        repository.connection = connection(List.of("1448"));
        repository.bugs.add(verifiedResolvedBug());
        gateway.existingMarkers.add(
                "[WorkCove-Codex-Test:run-20261029-legacy]");

        var result = service.commentTestResult(
                OWNER_ID,
                WORKSPACE_ID,
                1L,
                "run-20261029-legacy",
                "研发环境 · Chrome 141",
                "完成页面复验。",
                List.of(new ZentaoTestAttachment(
                        "bug-fixed.png",
                        "image/png",
                        new byte[] {1, 2, 3})));

        assertTrue(result.alreadyExists());
        assertTrue(result.screenshotsUploaded());
        assertEquals("verified_resolved", result.bug().platformStatus());
        assertTrue(result.bug().verificationCommentAt() != null);
        assertEquals(1, gateway.uploadedFiles.size());
        assertTrue(gateway.commentedText.contains(
                "【Codex 自动化测试补充截图】"));
        assertTrue(gateway.commentedText.contains(
                "<img src=\"http://zentao.example.com/file-read-1.png\""));
        assertEquals(
                "[WorkCove-Codex-Test-Images:run-20261029-legacy]",
                gateway.commentMarker);
    }

    private static ZentaoConnection connection(List<String> projectIds) {
        return new ZentaoConnection(
                1L,
                OWNER_ID,
                WORKSPACE_ID,
                "http://zentao.example.com/zentao",
                "yong",
                projectIds,
                "encrypted:secret",
                null,
                NOW,
                NOW);
    }

    private static ZentaoBug bug(boolean localDeleted) {
        return new ZentaoBug(
                1L,
                OWNER_ID,
                WORKSPACE_ID,
                "1024",
                "1448",
                "AI 安全网关",
                "1",
                "AI 安全网关产品",
                "同步白屏",
                "2",
                "1",
                "active",
                false,
                "刷新后白屏",
                "qa",
                "2026-10-27 09:00:00",
                "yong",
                "panyong",
                false,
                localDeleted,
                "pending_verification",
                "none",
                "unknown",
                null,
                "",
                null,
                null,
                null,
                null,
                null,
                NOW,
                NOW,
                NOW);
    }

    private static ZentaoBug bugWithPeople(
            String openedBy,
            String assignedTo,
            String resolvedBy) {
        ZentaoBug bug = bug(false);
        return new ZentaoBug(
                bug.id(),
                bug.ownerId(),
                bug.workspaceId(),
                bug.remoteId(),
                bug.projectId(),
                bug.projectName(),
                bug.productId(),
                bug.productName(),
                bug.title(),
                bug.severity(),
                bug.priority(),
                bug.status(),
                bug.confirmed(),
                bug.steps(),
                openedBy,
                bug.openedDate(),
                assignedTo,
                resolvedBy,
                bug.active(),
                bug.localDeleted(),
                bug.platformStatus(),
                bug.verificationStatus(),
                bug.verificationVerdict(),
                bug.verificationCompletedAt(),
                bug.resolution(),
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                bug.verificationCommentAt(),
                bug.resolutionAt(),
                bug.lastSyncedAt(),
                bug.createdAt(),
                bug.updatedAt());
    }

    private static ZentaoBuild build(
            String remoteId,
            String name,
            List<String> bugIds) {
        return new ZentaoBuild(
                null,
                OWNER_ID,
                WORKSPACE_ID,
                remoteId,
                "1448",
                "AI 安全网关",
                "1",
                "AI 安全网关产品",
                "1455",
                name,
                "success",
                "panyong",
                "2026-10-29 09:00:00",
                "研发构建",
                "abc123",
                bugIds,
                NOW,
                NOW,
                NOW);
    }

    private static ZentaoBug pendingVerifiedBug() {
        ZentaoBug bug = bug(false);
        return new ZentaoBug(
                bug.id(),
                bug.ownerId(),
                bug.workspaceId(),
                bug.remoteId(),
                bug.projectId(),
                bug.projectName(),
                bug.productId(),
                bug.productName(),
                bug.title(),
                bug.severity(),
                bug.priority(),
                bug.status(),
                bug.confirmed(),
                bug.steps(),
                bug.openedBy(),
                bug.openedDate(),
                bug.assignedTo(),
                bug.resolvedBy(),
                bug.active(),
                bug.localDeleted(),
                bug.platformStatus(),
                "passed",
                "bug",
                NOW,
                bug.resolution(),
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                NOW,
                bug.resolutionAt(),
                bug.lastSyncedAt(),
                bug.createdAt(),
                bug.updatedAt());
    }

    private static ZentaoBug verifiedResolvedBug() {
        ZentaoBug bug = pendingVerifiedBug();
        return new ZentaoBug(
                bug.id(),
                bug.ownerId(),
                bug.workspaceId(),
                bug.remoteId(),
                bug.projectId(),
                bug.projectName(),
                bug.productId(),
                bug.productName(),
                bug.title(),
                bug.severity(),
                bug.priority(),
                "resolved",
                bug.confirmed(),
                bug.steps(),
                bug.openedBy(),
                bug.openedDate(),
                bug.assignedTo(),
                bug.resolvedBy(),
                false,
                bug.localDeleted(),
                "verified_resolved",
                bug.verificationStatus(),
                bug.verificationVerdict(),
                bug.verificationCompletedAt(),
                "fixed",
                bug.solutionText(),
                bug.reasonText(),
                bug.solutionCommentAt(),
                null,
                NOW,
                bug.lastSyncedAt(),
                bug.createdAt(),
                bug.updatedAt());
    }

    private static final class PassThroughCipher
            implements CredentialCipher {

        @Override
        public String encrypt(String rawValue) {
            return "encrypted:" + rawValue;
        }

        @Override
        public String decrypt(String encryptedValue) {
            return encryptedValue.replace("encrypted:", "");
        }
    }

    private static final class FakeGateway implements ZentaoGateway {

        private final List<String> loadedProjectIds = new ArrayList<>();
        private String mediaSource = "";
        private String confirmedBugId = "";
        private String confirmedAssignedTo = "";
        private String commentedBugId = "";
        private String commentedText = "";
        private String commentMarker = "";
        private String resolvedBugId = "";
        private String resolvedAssignedTo = "";
        private String resolvedResolution = "";
        private String resolvedComment = "";
        private final Set<String> existingMarkers = new HashSet<>();
        private final List<UploadFile> uploadedFiles = new ArrayList<>();
        private CreateBuild createdBuild;
        private CreateTestTask createdTestTask;
        private String linkedBuildId = "";
        private List<String> linkedBugIds = List.of();
        private String unlinkedBuildId = "";
        private List<String> unlinkedBugIds = List.of();
        private String remoteBugStatus = "active";

        @Override
        public String authenticate(
                String baseUrl,
                String username,
                String password) {
            return "token";
        }

        @Override
        public List<Project> listProjects(String baseUrl, String token) {
            return List.of(
                    new Project("1448", "AI 安全网关", "doing"),
                    new Project("9999", "已关闭项目", "closed"));
        }

        @Override
        public List<Product> listProducts(String baseUrl, String token) {
            return List.of(new Product("2", "其他产品"));
        }

        @Override
        public Product getProduct(
                String baseUrl,
                String token,
                String productId) {
            return new Product(productId, "AI 安全网关产品");
        }

        @Override
        public List<RemoteBug> listProjectBugs(
                String baseUrl,
                String token,
                String projectId,
                String assignedTo) {
            loadedProjectIds.add(projectId);
            return List.of(new RemoteBug(
                    "1024",
                    projectId,
                    "",
                    "1",
                    "同步白屏",
                    "2",
                    "1",
                    remoteBugStatus,
                    false,
                    "刷新后白屏",
                    "qa",
                    "2026-10-27 09:00:00",
                    "yong",
                    "panyong"));
        }

        @Override
        public List<RemoteBuild> listProjectBuilds(
                String baseUrl,
                String token,
                String projectId) {
            return List.of(new RemoteBuild(
                    "501",
                    projectId,
                    "1",
                    projectId,
                    "v3.0.2-R100",
                    "success",
                    "panyong",
                    "2026-10-29 09:00:00",
                    "研发构建",
                    "abc123",
                    List.of("1024")));
        }

        @Override
        public List<RemoteStory> listProjectStories(
                String baseUrl,
                String token,
                String projectId) {
            return List.of(new RemoteStory(
                    "2001",
                    projectId,
                    "1",
                    "【功能测试】需求同步",
                    "active",
                    "wait",
                    "1",
                    "feature",
                    "story",
                    "8",
                    "qa",
                    "2026-10-30 09:00:00",
                    "yong",
                    "2026-10-30 10:00:00"));
        }

        @Override
        public List<RemoteExecution> listProjectExecutions(
                String baseUrl,
                String token,
                String projectId) {
            return List.of(new RemoteExecution(
                    "1455",
                    projectId,
                    "1",
                    "【主线】AISG_V3.0.2_R100",
                    "doing"));
        }

        @Override
        public List<RemoteSystem> listProductSystems(
                String baseUrl,
                String token,
                String productId) {
            return List.of(new RemoteSystem(
                    "127",
                    productId,
                    "大模型应用防火墙"));
        }

        @Override
        public List<RemoteUser> listUsers(
                String baseUrl,
                String token) {
            return List.of(
                    new RemoteUser("yong", "潘勇"),
                    new RemoteUser("qa", "测试"));
        }

        @Override
        public List<RemoteTestReport> listProductTestReports(
                String baseUrl,
                String token,
                String productId) {
            return List.of(new RemoteTestReport("42", "回归报告"));
        }

        @Override
        public CreatedBuild createBuild(
                String baseUrl,
                String token,
                CreateBuild createBuild) {
            createdBuild = createBuild;
            return new CreatedBuild("900", createBuild.name());
        }

        @Override
        public CreatedTestTask createTestTask(
                String baseUrl,
                String token,
                CreateTestTask createTestTask) {
            createdTestTask = createTestTask;
            return new CreatedTestTask("901", createTestTask.name());
        }

        @Override
        public void linkBugs(
                String baseUrl,
                String token,
                String username,
                String password,
                String remoteBuildId,
                List<String> remoteBugIds) {
            linkedBuildId = remoteBuildId;
            linkedBugIds = List.copyOf(remoteBugIds);
        }

        @Override
        public void unlinkBugs(
                String baseUrl,
                String token,
                String username,
                String password,
                String remoteBuildId,
                List<String> remoteBugIds) {
            unlinkedBuildId = remoteBuildId;
            unlinkedBugIds = List.copyOf(remoteBugIds);
        }

        @Override
        public void resolveBug(
                String baseUrl,
                String token,
                String remoteBugId,
                String assignedTo,
                String resolution,
                String comment) {
            resolvedBugId = remoteBugId;
            resolvedAssignedTo = assignedTo;
            resolvedResolution = resolution;
            resolvedComment = comment;
        }

        @Override
        public String bugStatus(
                String baseUrl,
                String token,
                String remoteBugId) {
            return remoteBugStatus;
        }

        @Override
        public void confirmBug(
                String baseUrl,
                String token,
                String remoteBugId,
                String assignedTo,
                String comment) {
            confirmedBugId = remoteBugId;
            confirmedAssignedTo = assignedTo;
        }

        @Override
        public boolean commentBug(
                String baseUrl,
                String token,
                String remoteBugId,
                String comment,
                String marker) {
            commentedBugId = remoteBugId;
            commentedText = comment;
            commentMarker = marker;
            return false;
        }

        @Override
        public boolean hasBugComment(
                String baseUrl,
                String token,
                String remoteBugId,
                String marker) {
            return existingMarkers.contains(marker);
        }

        @Override
        public List<UploadedBugFile> uploadBugFiles(
                String baseUrl,
                String token,
                String remoteBugId,
                List<UploadFile> files) {
            uploadedFiles.addAll(files);
            return files.stream()
                    .map(file -> new UploadedBugFile(
                            "1",
                            file.filename(),
                            "http://zentao.example.com/file-read-1.png"))
                    .toList();
        }

        @Override
        public MediaFile fetchMedia(
                String baseUrl,
                String token,
                String remoteBugId,
                String source) {
            mediaSource = source;
            return new MediaFile(
                    new byte[] {1, 2, 3},
                    "image/png");
        }
    }

    private static final class InMemoryRepository
            implements ZentaoRepository {

        private ZentaoConnection connection;
        private final List<ZentaoBug> bugs = new ArrayList<>();
        private final List<ZentaoBuild> builds = new ArrayList<>();
        private final List<ZentaoBuildBugManualVerification>
                manualVerifications = new ArrayList<>();
        private final List<ZentaoStory> stories = new ArrayList<>();
        private long nextId = 1L;
        private long nextBuildId = 1L;
        private long nextStoryId = 1L;

        @Override
        public Optional<ZentaoConnection> findConnection(
                long ownerId,
                String workspaceId) {
            return Optional.ofNullable(connection)
                    .filter((value) ->
                            value.ownerId() == ownerId
                                    && value.workspaceId().equals(workspaceId));
        }

        @Override
        public ZentaoConnection saveConnection(ZentaoConnection value) {
            connection = value;
            return value;
        }

        @Override
        public List<ZentaoBug> findBugs(long ownerId, String workspaceId) {
            return bugs.stream()
                    .filter((bug) -> !bug.localDeleted())
                    .toList();
        }

        @Override
        public Optional<ZentaoBug> findBug(
                long ownerId,
                String workspaceId,
                long id) {
            return bugs.stream()
                    .filter((bug) ->
                            bug.ownerId() == ownerId
                                    && bug.workspaceId().equals(workspaceId)
                                    && bug.id() == id)
                    .findFirst();
        }

        @Override
        public Optional<ZentaoBug> findBugByRemote(
                long ownerId,
                String workspaceId,
                String productId,
                String remoteId) {
            return bugs.stream()
                    .filter((bug) ->
                            bug.ownerId() == ownerId
                                    && bug.workspaceId().equals(workspaceId)
                                    && bug.productId().equals(productId)
                            && bug.remoteId().equals(remoteId))
                    .findFirst();
        }

        @Override
        public ZentaoBug saveBug(ZentaoBug bug) {
            ZentaoBug saved = bug.id() == null
                    ? copyBug(bug, nextId++, bug.active(), bug.localDeleted())
                    : bug;
            bugs.removeIf((item) -> item.id().equals(saved.id()));
            bugs.add(saved);
            return saved;
        }

        @Override
        public void markBugsInactive(long ownerId, String workspaceId) {
            for (int index = 0; index < bugs.size(); index++) {
                ZentaoBug bug = bugs.get(index);
                if (bug.localDeleted()) continue;
                bugs.set(index, copyBug(bug, bug.id(), false, false));
            }
        }

        @Override
        public void deleteBugs(long ownerId, String workspaceId) {
            bugs.clear();
        }

        @Override
        public void deleteBugLocally(
                long ownerId,
                String workspaceId,
                long bugId) {
            for (int index = 0; index < bugs.size(); index++) {
                ZentaoBug bug = bugs.get(index);
                if (bug.id() != bugId) continue;
                bugs.set(index, copyBug(bug, bug.id(), false, true));
            }
        }

        private static ZentaoBug copyBug(
                ZentaoBug bug,
                long id,
                boolean active,
                boolean localDeleted) {
            return new ZentaoBug(
                    id,
                    bug.ownerId(),
                    bug.workspaceId(),
                    bug.remoteId(),
                    bug.projectId(),
                    bug.projectName(),
                    bug.productId(),
                    bug.productName(),
                    bug.title(),
                    bug.severity(),
                    bug.priority(),
                    bug.status(),
                    bug.confirmed(),
                    bug.steps(),
                    bug.openedBy(),
                    bug.openedDate(),
                    bug.assignedTo(),
                    bug.resolvedBy(),
                    active,
                    localDeleted,
                    bug.platformStatus(),
                    bug.verificationStatus(),
                    bug.verificationVerdict(),
                    bug.verificationCompletedAt(),
                    bug.resolution(),
                    bug.solutionText(),
                    bug.reasonText(),
                    bug.solutionCommentAt(),
                    bug.verificationCommentAt(),
                    bug.resolutionAt(),
                    bug.lastSyncedAt(),
                    bug.createdAt(),
                    bug.updatedAt());
        }

        @Override
        public List<ZentaoBuild> findBuilds(
                long ownerId,
                String workspaceId) {
            return builds.stream()
                    .filter((build) ->
                            build.ownerId() == ownerId
                                    && build.workspaceId().equals(workspaceId))
                    .toList();
        }

        @Override
        public Optional<ZentaoBuild> findBuildByRemote(
                long ownerId,
                String workspaceId,
                String projectId,
                String remoteId) {
            return builds.stream()
                    .filter((build) ->
                            build.ownerId() == ownerId
                                    && build.workspaceId().equals(workspaceId)
                                    && build.projectId().equals(projectId)
                                    && build.remoteId().equals(remoteId))
                    .findFirst();
        }

        @Override
        public ZentaoBuild saveBuild(ZentaoBuild build) {
            ZentaoBuild saved = build.id() == null
                    ? new ZentaoBuild(
                            nextBuildId++,
                            build.ownerId(),
                            build.workspaceId(),
                            build.remoteId(),
                            build.projectId(),
                            build.projectName(),
                            build.productId(),
                            build.productName(),
                            build.executionId(),
                            build.name(),
                            build.status(),
                            build.builder(),
                            build.buildDate(),
                            build.description(),
                            build.scmRevision(),
                            build.bugIds(),
                            build.lastSyncedAt(),
                            build.createdAt(),
                            build.updatedAt())
                    : build;
            builds.removeIf((item) -> item.id().equals(saved.id()));
            builds.add(saved);
            return saved;
        }

        @Override
        public List<ZentaoBuildBugManualVerification>
                findBuildBugManualVerifications(
                        long ownerId,
                        String workspaceId,
                        String remoteBuildId) {
            return manualVerifications.stream()
                    .filter(item -> item.remoteBuildId()
                            .equals(remoteBuildId))
                    .toList();
        }

        @Override
        public ZentaoBuildBugManualVerification
                saveBuildBugManualVerification(
                        long ownerId,
                        String workspaceId,
                        ZentaoBuildBugManualVerification verification) {
            manualVerifications.removeIf(item ->
                    item.remoteBuildId().equals(
                            verification.remoteBuildId())
                            && item.remoteBugId().equals(
                            verification.remoteBugId()));
            manualVerifications.add(verification);
            return verification;
        }

        @Override
        public void deleteBuilds(long ownerId, String workspaceId) {
            builds.clear();
        }

        @Override
        public List<ZentaoStory> findStories(
                long ownerId,
                String workspaceId) {
            return stories.stream()
                    .filter((story) ->
                            story.ownerId() == ownerId
                                    && story.workspaceId().equals(workspaceId))
                    .toList();
        }

        @Override
        public Optional<ZentaoStory> findStoryByRemote(
                long ownerId,
                String workspaceId,
                String projectId,
                String remoteId) {
            return stories.stream()
                    .filter((story) ->
                            story.ownerId() == ownerId
                                    && story.workspaceId().equals(workspaceId)
                                    && story.projectId().equals(projectId)
                                    && story.remoteId().equals(remoteId))
                    .findFirst();
        }

        @Override
        public ZentaoStory saveStory(ZentaoStory story) {
            ZentaoStory saved = story.id() == null
                    ? new ZentaoStory(
                            nextStoryId++,
                            story.ownerId(),
                            story.workspaceId(),
                            story.remoteId(),
                            story.projectId(),
                            story.projectName(),
                            story.productId(),
                            story.productName(),
                            story.title(),
                            story.status(),
                            story.stage(),
                            story.priority(),
                            story.category(),
                            story.type(),
                            story.estimate(),
                            story.openedBy(),
                            story.openedDate(),
                            story.assignedTo(),
                            story.changedDate(),
                            story.lastSyncedAt(),
                            story.createdAt(),
                            story.updatedAt())
                    : story;
            stories.removeIf((item) -> item.id().equals(saved.id()));
            stories.add(saved);
            return saved;
        }

        @Override
        public void deleteStories(long ownerId, String workspaceId) {
            stories.clear();
        }
    }
}
