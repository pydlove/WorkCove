package com.pydlove.workcove.development.domain.repository;

import com.pydlove.workcove.development.domain.model.ZentaoBug;
import com.pydlove.workcove.development.domain.model.ZentaoBuild;
import com.pydlove.workcove.development.domain.model.ZentaoBuildBugManualVerification;
import com.pydlove.workcove.development.domain.model.ZentaoConnection;
import com.pydlove.workcove.development.domain.model.ZentaoStory;

import java.util.List;
import java.util.Optional;

public interface ZentaoRepository {

    Optional<ZentaoConnection> findConnection(long ownerId, String workspaceId);

    ZentaoConnection saveConnection(ZentaoConnection connection);

    List<ZentaoBug> findBugs(long ownerId, String workspaceId);

    Optional<ZentaoBug> findBug(
            long ownerId,
            String workspaceId,
            long id);

    Optional<ZentaoBug> findBugByRemote(
            long ownerId,
            String workspaceId,
            String productId,
            String remoteId);

    ZentaoBug saveBug(ZentaoBug bug);

    void markBugsInactive(long ownerId, String workspaceId);

    void deleteBugs(long ownerId, String workspaceId);

    void deleteBugLocally(
            long ownerId,
            String workspaceId,
            long bugId);

    List<ZentaoBuild> findBuilds(long ownerId, String workspaceId);

    Optional<ZentaoBuild> findBuildByRemote(
            long ownerId,
            String workspaceId,
            String projectId,
            String remoteId);

    ZentaoBuild saveBuild(ZentaoBuild build);

    List<ZentaoBuildBugManualVerification> findBuildBugManualVerifications(
            long ownerId,
            String workspaceId,
            String remoteBuildId);

    ZentaoBuildBugManualVerification saveBuildBugManualVerification(
            long ownerId,
            String workspaceId,
            ZentaoBuildBugManualVerification verification);

    void deleteBuilds(long ownerId, String workspaceId);

    List<ZentaoStory> findStories(long ownerId, String workspaceId);

    Optional<ZentaoStory> findStoryByRemote(
            long ownerId,
            String workspaceId,
            String projectId,
            String remoteId);

    ZentaoStory saveStory(ZentaoStory story);

    void deleteStories(long ownerId, String workspaceId);
}
