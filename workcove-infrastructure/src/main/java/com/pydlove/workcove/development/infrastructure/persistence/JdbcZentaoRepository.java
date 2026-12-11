package com.pydlove.workcove.development.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pydlove.workcove.development.domain.model.ZentaoBug;
import com.pydlove.workcove.development.domain.model.ZentaoBuild;
import com.pydlove.workcove.development.domain.model.ZentaoBuildBugManualVerification;
import com.pydlove.workcove.development.domain.model.ZentaoConnection;
import com.pydlove.workcove.development.domain.model.ZentaoStory;
import com.pydlove.workcove.development.domain.repository.ZentaoRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcZentaoRepository implements ZentaoRepository {

    private static final RowMapper<ZentaoBug> BUG_MAPPER =
            JdbcZentaoRepository::mapBug;
    private static final RowMapper<ZentaoStory> STORY_MAPPER =
            JdbcZentaoRepository::mapStory;
    private static final TypeReference<List<String>> STRING_LIST =
            new TypeReference<>() {
            };

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final RowMapper<ZentaoBuild> buildMapper;

    public JdbcZentaoRepository(
            JdbcTemplate jdbc,
            ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.buildMapper = this::mapBuild;
    }

    @Override
    public Optional<ZentaoConnection> findConnection(
            long ownerId,
            String workspaceId) {
        List<ZentaoConnection> connections = jdbc.query(
                """
                SELECT id, owner_id, workspace_id, base_url, username,
                       project_ids, password_ciphertext, last_synced_at,
                       created_at, updated_at
                FROM zentao_connection
                WHERE owner_id = ? AND workspace_id = ?
                """,
                this::mapConnection,
                ownerId,
                workspaceId);
        return connections.stream().findFirst();
    }

    @Override
    public ZentaoConnection saveConnection(ZentaoConnection connection) {
        jdbc.update(
                """
                INSERT INTO zentao_connection (
                    owner_id, workspace_id, base_url, username,
                    project_ids, password_ciphertext, last_synced_at,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    base_url = VALUES(base_url),
                    username = VALUES(username),
                    project_ids = VALUES(project_ids),
                    password_ciphertext = VALUES(password_ciphertext),
                    last_synced_at = VALUES(last_synced_at),
                    updated_at = VALUES(updated_at)
                """,
                connection.ownerId(),
                connection.workspaceId(),
                connection.baseUrl(),
                connection.username(),
                projectIdsJson(connection.projectIds()),
                connection.passwordCiphertext(),
                timestamp(connection.lastSyncedAt()),
                timestamp(connection.createdAt()),
                timestamp(connection.updatedAt()));
        return findConnection(connection.ownerId(), connection.workspaceId())
                .orElseThrow();
    }

    @Override
    public List<ZentaoBug> findBugs(long ownerId, String workspaceId) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_bug
                WHERE owner_id = ? AND workspace_id = ?
                  AND local_deleted = FALSE
                ORDER BY active DESC, updated_at DESC, id DESC
                """,
                BUG_MAPPER,
                ownerId,
                workspaceId);
    }

    @Override
    public Optional<ZentaoBug> findBug(
            long ownerId,
            String workspaceId,
            long id) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_bug
                WHERE id = ? AND owner_id = ? AND workspace_id = ?
                """,
                BUG_MAPPER,
                id,
                ownerId,
                workspaceId).stream().findFirst();
    }

    @Override
    public Optional<ZentaoBug> findBugByRemote(
            long ownerId,
            String workspaceId,
            String productId,
            String remoteId) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_bug
                WHERE owner_id = ?
                  AND workspace_id = ?
                  AND product_id = ?
                  AND remote_id = ?
                """,
                BUG_MAPPER,
                ownerId,
                workspaceId,
                productId,
                remoteId).stream().findFirst();
    }

    @Override
    public ZentaoBug saveBug(ZentaoBug bug) {
        if (bug.id() == null) {
            jdbc.update(
                    """
                    INSERT INTO zentao_bug (
                        owner_id, workspace_id, remote_id, project_id,
                        project_name, product_id, product_name, title,
                        severity, priority, status, confirmed, steps, opened_by,
                        opened_date, assigned_to, resolved_by, active, local_deleted,
                        local_resolved, local_status, verification_status,
                        verification_verdict, verification_completed_at,
                        resolution, solution_text, reason_text,
                        solution_comment_at, verification_comment_at,
                        resolution_at, pushed_at,
                        last_synced_at, created_at, updated_at
                    )
                    VALUES (
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, ?, ?
                    )
                    """,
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
                    !"pending_fix".equals(bug.platformStatus())
                            && !"fixing".equals(bug.platformStatus()),
                    bug.platformStatus(),
                    bug.verificationStatus(),
                    bug.verificationVerdict(),
                    timestamp(bug.verificationCompletedAt()),
                    bug.resolution(),
                    bug.solutionText(),
                    bug.reasonText(),
                    timestamp(bug.solutionCommentAt()),
                    timestamp(bug.verificationCommentAt()),
                    timestamp(bug.resolutionAt()),
                    timestamp(bug.resolutionAt()),
                    timestamp(bug.lastSyncedAt()),
                    timestamp(bug.createdAt()),
                    timestamp(bug.updatedAt()));
        } else {
            jdbc.update(
                    """
                    UPDATE zentao_bug
                    SET project_id = ?,
                        project_name = ?,
                        product_name = ?,
                        title = ?,
                        severity = ?,
                        priority = ?,
                        status = ?,
                        confirmed = ?,
                        steps = ?,
                        opened_by = ?,
                        opened_date = ?,
                        assigned_to = ?,
                        resolved_by = ?,
                        active = ?,
                        local_deleted = ?,
                        local_resolved = ?,
                        local_status = ?,
                        verification_status = ?,
                        verification_verdict = ?,
                        verification_completed_at = ?,
                        resolution = ?,
                        solution_text = ?,
                        reason_text = ?,
                        solution_comment_at = ?,
                        verification_comment_at = ?,
                        resolution_at = ?,
                        pushed_at = ?,
                        last_synced_at = ?,
                        updated_at = ?
                    WHERE id = ? AND owner_id = ? AND workspace_id = ?
                    """,
                    bug.projectId(),
                    bug.projectName(),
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
                    !"pending_fix".equals(bug.platformStatus())
                            && !"fixing".equals(bug.platformStatus()),
                    bug.platformStatus(),
                    bug.verificationStatus(),
                    bug.verificationVerdict(),
                    timestamp(bug.verificationCompletedAt()),
                    bug.resolution(),
                    bug.solutionText(),
                    bug.reasonText(),
                    timestamp(bug.solutionCommentAt()),
                    timestamp(bug.verificationCommentAt()),
                    timestamp(bug.resolutionAt()),
                    timestamp(bug.resolutionAt()),
                    timestamp(bug.lastSyncedAt()),
                    timestamp(bug.updatedAt()),
                    bug.id(),
                    bug.ownerId(),
                    bug.workspaceId());
        }
        if (bug.id() != null) return bug;
        return findBugByRemote(
                bug.ownerId(),
                bug.workspaceId(),
                bug.productId(),
                bug.remoteId()).orElseThrow();
    }

    @Override
    public void markBugsInactive(long ownerId, String workspaceId) {
        jdbc.update(
                """
                UPDATE zentao_bug
                SET active = FALSE, updated_at = CURRENT_TIMESTAMP(3)
                WHERE owner_id = ? AND workspace_id = ? AND active = TRUE
                """,
                ownerId,
                workspaceId);
    }

    @Override
    public void deleteBugs(long ownerId, String workspaceId) {
        jdbc.update(
                """
                DELETE FROM zentao_bug
                WHERE owner_id = ? AND workspace_id = ?
                """,
                ownerId,
                workspaceId);
    }

    @Override
    public void deleteBugLocally(
            long ownerId,
            String workspaceId,
            long bugId) {
        jdbc.update(
                """
                UPDATE zentao_bug
                SET local_deleted = TRUE,
                    active = FALSE,
                    updated_at = CURRENT_TIMESTAMP(3)
                WHERE id = ? AND owner_id = ? AND workspace_id = ?
                """,
                bugId,
                ownerId,
                workspaceId);
    }

    @Override
    public List<ZentaoBuild> findBuilds(
            long ownerId,
            String workspaceId) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_build
                WHERE owner_id = ? AND workspace_id = ?
                ORDER BY build_date DESC, updated_at DESC, id DESC
                """,
                buildMapper,
                ownerId,
                workspaceId);
    }

    @Override
    public Optional<ZentaoBuild> findBuildByRemote(
            long ownerId,
            String workspaceId,
            String projectId,
            String remoteId) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_build
                WHERE owner_id = ?
                  AND workspace_id = ?
                  AND project_id = ?
                  AND remote_id = ?
                """,
                buildMapper,
                ownerId,
                workspaceId,
                projectId,
                remoteId).stream().findFirst();
    }

    @Override
    public ZentaoBuild saveBuild(ZentaoBuild build) {
        if (build.id() == null) {
            jdbc.update(
                    """
                    INSERT INTO zentao_build (
                        owner_id, workspace_id, remote_id, project_id,
                        project_name, product_id, product_name, execution_id,
                        name, status, builder, build_date, description,
                        scm_revision, bug_ids, last_synced_at, created_at,
                        updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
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
                    bugIdsJson(build.bugIds()),
                    timestamp(build.lastSyncedAt()),
                    timestamp(build.createdAt()),
                    timestamp(build.updatedAt()));
        } else {
            jdbc.update(
                    """
                    UPDATE zentao_build
                    SET project_name = ?,
                        product_id = ?,
                        product_name = ?,
                        execution_id = ?,
                        name = ?,
                        status = ?,
                        builder = ?,
                        build_date = ?,
                        description = ?,
                        scm_revision = ?,
                        bug_ids = ?,
                        last_synced_at = ?,
                        updated_at = ?
                    WHERE id = ? AND owner_id = ? AND workspace_id = ?
                    """,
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
                    bugIdsJson(build.bugIds()),
                    timestamp(build.lastSyncedAt()),
                    timestamp(build.updatedAt()),
                    build.id(),
                    build.ownerId(),
                    build.workspaceId());
        }
        if (build.id() != null) return build;
        return findBuildByRemote(
                build.ownerId(),
                build.workspaceId(),
                build.projectId(),
                build.remoteId()).orElseThrow();
    }

    @Override
    public List<ZentaoBuildBugManualVerification>
            findBuildBugManualVerifications(
                    long ownerId,
                    String workspaceId,
                    String remoteBuildId) {
        return jdbc.query(
                """
                SELECT remote_build_id, remote_bug_id, passed_at
                FROM zentao_build_bug_manual_verification
                WHERE owner_id = ?
                  AND workspace_id = ?
                  AND remote_build_id = ?
                ORDER BY passed_at DESC, id DESC
                """,
                (result, rowNumber) ->
                        new ZentaoBuildBugManualVerification(
                                result.getString("remote_build_id"),
                                result.getString("remote_bug_id"),
                                instant(result, "passed_at")),
                ownerId,
                workspaceId,
                remoteBuildId);
    }

    @Override
    public ZentaoBuildBugManualVerification
            saveBuildBugManualVerification(
                    long ownerId,
                    String workspaceId,
                    ZentaoBuildBugManualVerification verification) {
        jdbc.update(
                """
                INSERT INTO zentao_build_bug_manual_verification (
                    owner_id, workspace_id, remote_build_id,
                    remote_bug_id, passed_at, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    passed_at = VALUES(passed_at),
                    updated_at = VALUES(updated_at)
                """,
                ownerId,
                workspaceId,
                verification.remoteBuildId(),
                verification.remoteBugId(),
                timestamp(verification.passedAt()),
                timestamp(verification.passedAt()),
                timestamp(verification.passedAt()));
        return findBuildBugManualVerifications(
                ownerId,
                workspaceId,
                verification.remoteBuildId())
                .stream()
                .filter(item -> item.remoteBugId()
                        .equals(verification.remoteBugId()))
                .findFirst()
                .orElse(verification);
    }

    @Override
    public void deleteBuilds(long ownerId, String workspaceId) {
        jdbc.update(
                """
                DELETE FROM zentao_build
                WHERE owner_id = ? AND workspace_id = ?
                """,
                ownerId,
                workspaceId);
    }

    @Override
    public List<ZentaoStory> findStories(
            long ownerId,
            String workspaceId) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_story
                WHERE owner_id = ? AND workspace_id = ?
                ORDER BY changed_date DESC, updated_at DESC, id DESC
                """,
                STORY_MAPPER,
                ownerId,
                workspaceId);
    }

    @Override
    public Optional<ZentaoStory> findStoryByRemote(
            long ownerId,
            String workspaceId,
            String projectId,
            String remoteId) {
        return jdbc.query(
                """
                SELECT *
                FROM zentao_story
                WHERE owner_id = ?
                  AND workspace_id = ?
                  AND project_id = ?
                  AND remote_id = ?
                """,
                STORY_MAPPER,
                ownerId,
                workspaceId,
                projectId,
                remoteId).stream().findFirst();
    }

    @Override
    public ZentaoStory saveStory(ZentaoStory story) {
        if (story.id() == null) {
            jdbc.update(
                    """
                    INSERT INTO zentao_story (
                        owner_id, workspace_id, remote_id, project_id,
                        project_name, product_id, product_name, title,
                        status, stage, priority, category, type, estimate,
                        opened_by, opened_date, assigned_to, changed_date,
                        last_synced_at, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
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
                    timestamp(story.lastSyncedAt()),
                    timestamp(story.createdAt()),
                    timestamp(story.updatedAt()));
        } else {
            jdbc.update(
                    """
                    UPDATE zentao_story
                    SET project_name = ?,
                        product_id = ?,
                        product_name = ?,
                        title = ?,
                        status = ?,
                        stage = ?,
                        priority = ?,
                        category = ?,
                        type = ?,
                        estimate = ?,
                        opened_by = ?,
                        opened_date = ?,
                        assigned_to = ?,
                        changed_date = ?,
                        last_synced_at = ?,
                        updated_at = ?
                    WHERE id = ? AND owner_id = ? AND workspace_id = ?
                    """,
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
                    timestamp(story.lastSyncedAt()),
                    timestamp(story.updatedAt()),
                    story.id(),
                    story.ownerId(),
                    story.workspaceId());
        }
        if (story.id() != null) return story;
        return findStoryByRemote(
                story.ownerId(),
                story.workspaceId(),
                story.projectId(),
                story.remoteId()).orElseThrow();
    }

    @Override
    public void deleteStories(long ownerId, String workspaceId) {
        jdbc.update(
                """
                DELETE FROM zentao_story
                WHERE owner_id = ? AND workspace_id = ?
                """,
                ownerId,
                workspaceId);
    }

    private ZentaoConnection mapConnection(
            ResultSet result,
            int rowNumber) throws SQLException {
        return new ZentaoConnection(
                result.getLong("id"),
                result.getLong("owner_id"),
                result.getString("workspace_id"),
                result.getString("base_url"),
                result.getString("username"),
                projectIds(result.getString("project_ids")),
                result.getString("password_ciphertext"),
                instant(result, "last_synced_at"),
                instant(result, "created_at"),
                instant(result, "updated_at"));
    }

    private static ZentaoBug mapBug(
            ResultSet result,
            int rowNumber) throws SQLException {
        return new ZentaoBug(
                result.getLong("id"),
                result.getLong("owner_id"),
                result.getString("workspace_id"),
                result.getString("remote_id"),
                result.getString("project_id"),
                result.getString("project_name"),
                result.getString("product_id"),
                result.getString("product_name"),
                result.getString("title"),
                result.getString("severity"),
                result.getString("priority"),
                result.getString("status"),
                result.getBoolean("confirmed"),
                result.getString("steps"),
                result.getString("opened_by"),
                result.getString("opened_date"),
                result.getString("assigned_to"),
                result.getString("resolved_by"),
                result.getBoolean("active"),
                result.getBoolean("local_deleted"),
                result.getString("local_status"),
                result.getString("verification_status"),
                result.getString("verification_verdict"),
                instant(result, "verification_completed_at"),
                result.getString("resolution"),
                result.getString("solution_text"),
                result.getString("reason_text"),
                instant(result, "solution_comment_at"),
                instant(result, "verification_comment_at"),
                instant(result, "resolution_at"),
                instant(result, "last_synced_at"),
                instant(result, "created_at"),
                instant(result, "updated_at"));
    }

    private ZentaoBuild mapBuild(
            ResultSet result,
            int rowNumber) throws SQLException {
        return new ZentaoBuild(
                result.getLong("id"),
                result.getLong("owner_id"),
                result.getString("workspace_id"),
                result.getString("remote_id"),
                result.getString("project_id"),
                result.getString("project_name"),
                result.getString("product_id"),
                result.getString("product_name"),
                result.getString("execution_id"),
                result.getString("name"),
                result.getString("status"),
                result.getString("builder"),
                result.getString("build_date"),
                result.getString("description"),
                result.getString("scm_revision"),
                bugIds(result.getString("bug_ids")),
                instant(result, "last_synced_at"),
                instant(result, "created_at"),
                instant(result, "updated_at"));
    }

    private static ZentaoStory mapStory(
            ResultSet result,
            int rowNumber) throws SQLException {
        return new ZentaoStory(
                result.getLong("id"),
                result.getLong("owner_id"),
                result.getString("workspace_id"),
                result.getString("remote_id"),
                result.getString("project_id"),
                result.getString("project_name"),
                result.getString("product_id"),
                result.getString("product_name"),
                result.getString("title"),
                result.getString("status"),
                result.getString("stage"),
                result.getString("priority"),
                result.getString("category"),
                result.getString("type"),
                result.getString("estimate"),
                result.getString("opened_by"),
                result.getString("opened_date"),
                result.getString("assigned_to"),
                result.getString("changed_date"),
                instant(result, "last_synced_at"),
                instant(result, "created_at"),
                instant(result, "updated_at"));
    }

    private List<String> projectIds(String value) {
        if (value == null || value.isBlank()) return List.of();
        try {
            return List.copyOf(
                    objectMapper.readValue(value, STRING_LIST));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "禅道项目配置无法解析",
                    exception);
        }
    }

    private String projectIdsJson(List<String> projectIds) {
        try {
            return objectMapper.writeValueAsString(
                    projectIds == null ? List.of() : projectIds);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "禅道项目配置无法保存",
                    exception);
        }
    }

    private List<String> bugIds(String value) {
        if (value == null || value.isBlank()) return List.of();
        try {
            return List.copyOf(
                    objectMapper.readValue(value, STRING_LIST));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "禅道构建关联 Bug 无法解析",
                    exception);
        }
    }

    private String bugIdsJson(List<String> bugIds) {
        try {
            return objectMapper.writeValueAsString(
                    bugIds == null ? List.of() : bugIds);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "禅道构建关联 Bug 无法保存",
                    exception);
        }
    }

    private static Instant instant(ResultSet result, String column)
            throws SQLException {
        Timestamp timestamp = result.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
