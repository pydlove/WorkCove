package com.pydlove.workcove.development.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.pydlove.workcove.development.domain.model.ZentaoBaseUrl;
import com.pydlove.workcove.development.domain.port.ZentaoGateway;
import com.pydlove.workcove.shared.domain.DomainException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HttpZentaoGateway implements ZentaoGateway {

    private static final int PAGE_SIZE = 1000;
    private static final int MAX_PAGES = 20;
    private static final int MAX_MEDIA_BYTES = 10 * 1024 * 1024;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Map<String, List<String>> mediaCookies =
            new ConcurrentHashMap<>();

    public HttpZentaoGateway(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public String authenticate(
            String baseUrl,
            String username,
            String password) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("account", username);
        body.put("password", password);
        HttpResponse<String> httpResponse = send(
                "POST",
                apiBase(baseUrl) + "/users/login",
                null,
                body,
                "application/json");
        JsonNode response = parseResponse(httpResponse);
        String token = response.path("token").asText("").trim();
        if (token.isEmpty()) {
            throw new DomainException("禅道登录成功但没有返回 Token");
        }
        List<String> cookies = httpResponse.headers().allValues("Set-Cookie");
        if (!cookies.isEmpty()) {
            mediaCookies.put(token, List.copyOf(cookies));
        }
        return token;
    }

    @Override
    public List<Project> listProjects(String baseUrl, String token) {
        List<Project> projects = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/projects"
                            + "?browseType=undone&recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = root.path("projects");
            if (!items.isArray() || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = item.path("id").asText("").trim();
                String status = item.path("status").asText("");
                if (id.isEmpty()
                        || "1".equals(item.path("deleted").asText("0"))
                        || "1".equals(item.path("isTpl").asText("0"))
                        || "closed".equalsIgnoreCase(status)) {
                    continue;
                }
                projects.add(new Project(
                        id,
                        item.path("name").asText("项目 " + id),
                        status));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return projects;
    }

    @Override
    public List<Product> listProducts(String baseUrl, String token) {
        List<Product> products = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/products"
                            + "?browseType=noclosed&recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = root.path("products");
            if (!items.isArray() || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = item.path("id").asText("").trim();
                if (id.isEmpty()) continue;
                products.add(new Product(
                        id,
                        item.path("name").asText("产品 " + id)));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return products;
    }

    @Override
    public Product getProduct(
            String baseUrl,
            String token,
            String productId) {
        JsonNode root = request(
                "GET",
                apiBase(baseUrl) + "/products/" + productId,
                token,
                null);
        JsonNode product = root.path("product");
        String id = text(product, "id");
        if (id.isEmpty()) id = productId;
        String name = text(product, "name");
        if (name.isEmpty()) name = "产品 " + id;
        return new Product(id, name);
    }

    @Override
    public List<RemoteBug> listProjectBugs(
            String baseUrl,
            String token,
            String projectId,
            String assignedTo) {
        List<RemoteBug> bugs = new ArrayList<>();
        String expectedAssignee = assignedTo == null ? "" : assignedTo.trim();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/projects/" + projectId + "/bugs"
                            + "?browseType=all&recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = root.path("bugs");
            if (!items.isArray() || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = item.path("id").asText("").trim();
                if (id.isEmpty()) continue;
                String assignee = text(item, "assignedTo");
                if (!expectedAssignee.isEmpty()
                        && !expectedAssignee.equalsIgnoreCase(assignee)) {
                    continue;
                }
                bugs.add(new RemoteBug(
                        id,
                        projectId,
                        "",
                        text(item, "product"),
                        text(item, "title"),
                        text(item, "severity"),
                        text(item, "pri"),
                        text(item, "status"),
                        booleanValue(item, "confirmed"),
                        text(item, "steps"),
                        text(item, "openedBy"),
                        text(item, "openedDate"),
                        assignee,
                        text(item, "resolvedBy")));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return bugs;
    }

    @Override
    public List<RemoteBuild> listProjectBuilds(
            String baseUrl,
            String token,
            String projectId) {
        List<RemoteBuild> builds = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/projects/" + projectId + "/builds"
                            + "?projectID=" + projectId
                            + "&recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = root.path("builds");
            if (!items.isArray()) items = root.path("data");
            if (!items.isArray() || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = text(item, "id");
                if (id.isEmpty()) continue;
                JsonNode product = item.path("product");
                String productId = product.isObject()
                        ? text(product, "id")
                        : product.asText("");
                String productName = product.isObject()
                        ? text(product, "name")
                        : product.asText("");
                String execution = text(item, "execution");
                if (execution.isEmpty()) execution = text(item, "project");
                String name = firstText(item, "name", "title");
                if (name.isEmpty()) name = "构建 " + id;
                builds.add(new RemoteBuild(
                        id,
                        projectId,
                        productId,
                        execution,
                        name,
                        firstText(item, "status", "result"),
                        firstText(item, "builder", "createdBy", "openedBy"),
                        firstText(item, "date", "createdDate", "createdAt"),
                        firstText(item, "desc", "description"),
                        firstText(
                                item,
                                "scmRevision",
                                "revision",
                                "scmPath"),
                        remoteIdList(item.path("bugs"))));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return builds;
    }

    @Override
    public List<RemoteStory> listProjectStories(
            String baseUrl,
            String token,
            String projectId) {
        List<RemoteStory> stories = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/projects/" + projectId + "/stories"
                            + "?recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = firstArray(root, "stories", "data");
            if (items == null || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = text(item, "id");
                if (id.isEmpty() || booleanValue(item, "deleted")) continue;
                JsonNode project = item.path("project");
                String itemProjectId = project.isObject()
                        ? text(project, "id")
                        : firstText(item, "project", "projectID");
                if (itemProjectId.isEmpty()) itemProjectId = projectId;
                JsonNode product = item.path("product");
                String productId = product.isObject()
                        ? text(product, "id")
                        : firstText(item, "product", "productID");
                stories.add(new RemoteStory(
                        id,
                        itemProjectId,
                        productId,
                        firstText(item, "title", "story"),
                        firstText(item, "status", "subStatus"),
                        text(item, "stage"),
                        firstText(item, "pri", "priority"),
                        text(item, "category"),
                        text(item, "type"),
                        text(item, "estimate"),
                        text(item, "openedBy"),
                        text(item, "openedDate"),
                        text(item, "assignedTo"),
                        firstText(
                                item,
                                "changedDate",
                                "lastEditedDate")));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return stories;
    }

    @Override
    public List<RemoteExecution> listProjectExecutions(
            String baseUrl,
            String token,
            String projectId) {
        List<RemoteExecution> executions = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/projects/" + projectId
                            + "/executions?recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = firstArray(root, "executions", "data");
            if (items == null || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = text(item, "id");
                if (id.isEmpty()) continue;
                JsonNode project = item.path("project");
                String itemProjectId = project.isObject()
                        ? text(project, "id")
                        : firstText(item, "project", "projectID");
                if (itemProjectId.isEmpty()) itemProjectId = projectId;
                JsonNode product = item.path("product");
                String itemProductId = product.isObject()
                        ? text(product, "id")
                        : firstText(item, "product", "productID");
                executions.add(new RemoteExecution(
                        id,
                        itemProjectId,
                        itemProductId,
                        firstText(item, "name", "title"),
                        text(item, "status")));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return executions;
    }

    @Override
    public List<RemoteSystem> listProductSystems(
            String baseUrl,
            String token,
            String productId) {
        List<RemoteSystem> systems = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/products/" + productId
                            + "/systems?recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = firstArray(
                    root,
                    "systems",
                    "appList",
                    "data");
            if (items == null || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = text(item, "id");
                if (id.isEmpty()) continue;
                JsonNode product = item.path("product");
                String itemProductId = product.isObject()
                        ? text(product, "id")
                        : firstText(item, "product", "productID");
                if (itemProductId.isEmpty()) itemProductId = productId;
                systems.add(new RemoteSystem(
                        id,
                        itemProductId,
                        firstText(item, "name", "title")));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return systems;
    }

    @Override
    public List<RemoteUser> listUsers(
            String baseUrl,
            String token) {
        List<RemoteUser> users = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/users"
                            + "?recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = firstArray(root, "users", "data");
            if (items == null || items.isEmpty()) break;
            for (JsonNode item : items) {
                if (booleanValue(item, "deleted")) continue;
                String account = firstText(
                        item,
                        "account",
                        "username",
                        "id");
                if (account.isEmpty()) continue;
                String name = firstText(
                        item,
                        "realname",
                        "realName",
                        "name");
                if (name.isEmpty()) name = account;
                users.add(new RemoteUser(account, name));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return users;
    }

    @Override
    public List<RemoteTestReport> listProductTestReports(
            String baseUrl,
            String token,
            String productId) {
        List<RemoteTestReport> reports = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode root = request(
                    "GET",
                    apiBase(baseUrl) + "/products/" + productId
                            + "/testreports?recPerPage=" + PAGE_SIZE
                            + "&pageID=" + page,
                    token,
                    null);
            JsonNode items = firstArray(
                    root,
                    "testreports",
                    "reports",
                    "data");
            if (items == null || items.isEmpty()) break;
            for (JsonNode item : items) {
                String id = text(item, "id");
                if (id.isEmpty()) continue;
                reports.add(new RemoteTestReport(
                        id,
                        firstText(item, "title", "name")));
            }
            if (items.size() < PAGE_SIZE) break;
        }
        return reports;
    }

    @Override
    public CreatedBuild createBuild(
            String baseUrl,
            String token,
            CreateBuild createBuild) {
        ObjectNode body = objectMapper.createObjectNode();
        /*
         * ZenTao's form fields use execution while its v2 documentation
         * uses executionID. Send both so the same request works across
         * ZenTao minor versions.
         */
        putId(body, "project", createBuild.projectId());
        putId(body, "projectID", createBuild.projectId());
        putId(body, "execution", createBuild.executionId());
        putId(body, "executionID", createBuild.executionId());
        putId(body, "product", createBuild.productId());
        putId(body, "system", createBuild.systemId());
        body.put("name", createBuild.name());
        body.put("builder", createBuild.builder());
        body.put("date", createBuild.date());
        if (!createBuild.downloadUrl().isBlank()) {
            body.put("filePath", createBuild.downloadUrl());
        }
        JsonNode response = request(
                "POST",
                apiBase(baseUrl) + "/builds",
                token,
                body);
        String id = responseId(response);
        if (id.isEmpty()) {
            throw new DomainException(
                    "禅道已返回成功，但没有返回构建 ID");
        }
        String name = firstText(
                responseNode(response, "build"),
                "name",
                "title");
        if (name.isEmpty()) name = createBuild.name();
        return new CreatedBuild(id, name);
    }

    @Override
    public CreatedTestTask createTestTask(
            String baseUrl,
            String token,
            CreateTestTask createTestTask) {
        ObjectNode body = objectMapper.createObjectNode();
        putId(body, "project", createTestTask.projectId());
        putId(body, "projectID", createTestTask.projectId());
        putId(body, "execution", createTestTask.executionId());
        putId(body, "executionID", createTestTask.executionId());
        putId(body, "product", createTestTask.productId());
        putId(body, "productID", createTestTask.productId());
        putId(body, "build", createTestTask.buildId());
        body.put("name", createTestTask.name());
        body.put("begin", createTestTask.begin());
        body.put("end", createTestTask.end());
        if (!createTestTask.status().isBlank()) {
            body.put("status", createTestTask.status());
        }
        if (!createTestTask.owner().isBlank()) {
            body.put("owner", createTestTask.owner());
        }
        if (!createTestTask.members().isBlank()) {
            body.put("members", createTestTask.members());
        }
        if (!createTestTask.testReport().isBlank()) {
            putId(body, "testreport", createTestTask.testReport());
        }
        if (!createTestTask.types().isEmpty()) {
            var types = body.putArray("type");
            createTestTask.types().forEach(types::add);
        }
        JsonNode response = request(
                "POST",
                apiBase(baseUrl) + "/testtasks",
                token,
                body);
        String id = responseId(response);
        if (id.isEmpty()) {
            throw new DomainException(
                    "禅道已返回成功，但没有返回测试单 ID");
        }
        String name = firstText(
                responseNode(response, "testtask"),
                "name",
                "title");
        if (name.isEmpty()) name = createTestTask.name();
        return new CreatedTestTask(id, name);
    }

    @Override
    public void linkBugs(
            String baseUrl,
            String token,
            String username,
            String password,
            String remoteBuildId,
            List<String> remoteBugIds) {
        if (remoteBugIds == null || remoteBugIds.isEmpty()) return;
        Map<String, String> cookies = loginWebSession(
                baseUrl,
                username,
                password);
        StringBuilder body = new StringBuilder();
        for (String bugId : remoteBugIds) {
            if (bugId == null || bugId.isBlank()) continue;
            if (body.length() > 0) body.append('&');
            body.append("bugs%5B%5D=")
                    .append(URLEncoder.encode(
                            bugId,
                            StandardCharsets.UTF_8));
        }
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(
                        ZentaoBaseUrl.normalize(baseUrl)
                                + "/build-linkBug-"
                                + pathSegment(
                                        remoteBuildId,
                                        "禅道构建 ID 无效")
                                + ".json"))
                .timeout(Duration.ofSeconds(30))
                .header(
                        "Accept",
                        "application/json, text/javascript, */*; q=0.01")
                .header(
                        "Content-Type",
                        "application/x-www-form-urlencoded; charset=UTF-8")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", ZentaoBaseUrl.normalize(baseUrl)
                        + "/build-view-"
                        + pathSegment(remoteBuildId, "禅道构建 ID 无效")
                        + ".html");
        if (token != null && !token.isBlank()) {
            builder.header("token", token);
            String cookie = cookieHeader(cookies);
            if (!cookie.isBlank()) builder.header("Cookie", cookie);
        }
        HttpResponse<String> response;
        try {
            response = httpClient.send(
                    builder.method(
                            "POST",
                            HttpRequest.BodyPublishers.ofString(
                                    body.toString(),
                                    StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(
                            StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("禅道构建关联请求已中断", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException("无法关联禅道构建和 Bug");
        }
        String responseBody = response.body() == null
                ? ""
                : response.body().trim();
        if (response.statusCode() >= 400
                || responseBody.contains("user-login")
                || responseBody.contains("登录已超时")) {
            throw new DomainException(
                    "禅道构建关联失败，请重新登录后重试");
        }
        parseResponse(response);
        verifyBuildBugLink(
                baseUrl,
                token,
                remoteBuildId,
                remoteBugIds);
    }

    @Override
    public void unlinkBugs(
            String baseUrl,
            String token,
            String username,
            String password,
            String remoteBuildId,
            List<String> remoteBugIds) {
        if (remoteBugIds == null || remoteBugIds.isEmpty()) return;
        Map<String, String> cookies = loginWebSession(
                baseUrl,
                username,
                password);
        String normalizedBase = ZentaoBaseUrl.normalize(baseUrl);
        String buildId = pathSegment(
                remoteBuildId,
                "禅道构建 ID 无效");
        for (String remoteBugId : remoteBugIds) {
            String bugId = pathSegment(
                    remoteBugId,
                    "禅道 Bug ID 无效");
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(
                            normalizedBase
                                    + "/projectbuild-unlinkBug-"
                                    + buildId
                                    + "-"
                                    + bugId
                                    + ".json"))
                    .timeout(Duration.ofSeconds(30))
                    .header(
                            "Accept",
                            "application/json, text/javascript, */*; q=0.01")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header(
                            "Referer",
                            normalizedBase
                                    + "/projectbuild-view-"
                                    + buildId
                                    + ".html");
            if (token != null && !token.isBlank()) {
                builder.header("token", token);
            }
            String cookie = cookieHeader(cookies);
            if (!cookie.isBlank()) builder.header("Cookie", cookie);
            HttpResponse<String> response;
            try {
                response = httpClient.send(
                        builder.method(
                                "POST",
                                HttpRequest.BodyPublishers.noBody()).build(),
                        HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(
                        "禅道构建取消关联请求已中断",
                        exception);
            } catch (IOException | IllegalArgumentException exception) {
                throw new DomainException(
                        "无法取消禅道构建与 Bug 的关联");
            }
            String responseBody = response.body() == null
                    ? ""
                    : response.body().trim();
            if (response.statusCode() >= 400
                    || responseBody.contains("user-login")
                    || responseBody.contains("登录已超时")) {
                throw new DomainException(
                        "取消构建关联失败，请重新登录后重试");
            }
            parseResponse(response);
            verifyBuildBugUnlink(
                    baseUrl,
                    token,
                    buildId,
                    bugId);
        }
    }

    @Override
    public String bugStatus(
            String baseUrl,
            String token,
            String remoteBugId) {
        JsonNode refreshed = request(
                "GET",
                apiBase(baseUrl) + "/bugs/" + remoteBugId,
                token,
                null);
        return refreshed.path("bug").path("status").asText("").trim();
    }

    @Override
    public void resolveBug(
            String baseUrl,
            String token,
            String remoteBugId,
            String assignedTo,
            String resolution,
            String comment) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("resolution", resolution);
        body.put("resolvedBuild", "trunk");
        body.put("assignedTo", assignedTo);
        body.put("comment", comment);
        request(
                "PUT",
                apiBase(baseUrl) + "/bugs/" + remoteBugId + "/resolve",
                token,
                body);
        JsonNode refreshed = request(
                "GET",
                apiBase(baseUrl) + "/bugs/" + remoteBugId,
                token,
                null);
        String status = refreshed.path("bug").path("status").asText("");
        if (!"resolved".equalsIgnoreCase(status)
                && !"closed".equalsIgnoreCase(status)) {
            throw new DomainException(
                    "禅道未确认本次解决操作，请检查解决版本或字段配置");
        }
        boolean commentPersisted = false;
        for (JsonNode action : refreshed.path("actions")) {
            if ("resolved".equalsIgnoreCase(
                    action.path("action").asText(""))
                    && action.path("comment").asText("")
                    .contains("由 8小时工作台回写")) {
                commentPersisted = true;
                break;
            }
        }
        if (!commentPersisted) {
            commentBug(
                    baseUrl,
                    token,
                    remoteBugId,
                    comment,
                    "由 8小时工作台回写");
        }
    }

    @Override
    public void confirmBug(
            String baseUrl,
            String token,
            String remoteBugId,
            String assignedTo,
            String comment) {
        JsonNode current = request(
                "GET",
                apiBase(baseUrl) + "/bugs/" + remoteBugId,
                token,
                null);
        JsonNode currentBug = current.path("bug");
        ObjectNode body = objectMapper.createObjectNode();
        body.put("assignedTo", assignedTo);
        body.put("pri", currentBug.path("pri").asInt(3));
        body.put("type", text(currentBug, "type"));
        body.put("status", text(currentBug, "status"));
        body.put("deadline", text(currentBug, "deadline"));
        if (currentBug.has("mailto")) {
            body.set("mailto", currentBug.get("mailto"));
        }
        body.put("comment", comment);
        request(
                "PUT",
                apiBase(baseUrl) + "/bugs/" + remoteBugId + "/confirm",
                token,
                body);
        JsonNode refreshed = request(
                "GET",
                apiBase(baseUrl) + "/bugs/" + remoteBugId,
                token,
                null);
        if (!booleanValue(refreshed.path("bug"), "confirmed")) {
            throw new DomainException(
                    "禅道未确认本次操作，请检查 Bug 状态或操作权限");
        }
    }

    @Override
    public boolean commentBug(
            String baseUrl,
            String token,
            String remoteBugId,
            String comment,
            String marker) {
        String bugUrl = apiBase(baseUrl) + "/bugs/" + remoteBugId;
        JsonNode current = request(
                "GET",
                bugUrl,
                token,
                null);
        if (hasBugComment(current, marker)) return true;

        ObjectNode body = objectMapper.createObjectNode();
        body.put("objectType", "bug");
        body.put("objectID", remoteBugId);
        body.put("actioncomment", comment);
        boolean webCommentAttempted = false;
        try {
            request(
                    "POST",
                    apiBase(baseUrl) + "/actions/comment",
                    token,
                    body);
        } catch (DomainException exception) {
            if (!"Not allowed".equalsIgnoreCase(
                    exception.getMessage().trim())) {
                throw exception;
            }
            webCommentAttempted = true;
        }
        if (webCommentAttempted) {
            commentBugViaWeb(
                    baseUrl,
                    token,
                    remoteBugId,
                    comment);
        }
        JsonNode refreshed = request(
                "GET",
                bugUrl,
                token,
                null);
        if (!hasBugComment(refreshed, marker)
                && !webCommentAttempted) {
            commentBugViaWeb(
                    baseUrl,
                    token,
                    remoteBugId,
                    comment);
            refreshed = request(
                    "GET",
                    bugUrl,
                    token,
                    null);
        }
        if (!hasBugComment(refreshed, marker)) {
            throw new DomainException(
                    "禅道未写入测试备注，请检查 Bug 是否已关闭或当前账号是否有备注权限");
        }
        return false;
    }

    private void commentBugViaWeb(
            String baseUrl,
            String token,
            String remoteBugId,
            String comment) {
        String cookie = cookieHeader(mediaCookies.get(token));
        if (cookie.isBlank()) {
            throw new DomainException(
                    "禅道评论接口被拒绝，且当前登录会话无法用于网页评论");
        }
        String url = baseUrl.replaceAll("/+$", "")
                + "/action-comment-bug-"
                + remoteBugId
                + ".html";
        String body = "actioncomment="
                + URLEncoder.encode(
                        comment,
                        StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "text/html,application/json")
                .header("Content-Type",
                        "application/x-www-form-urlencoded; charset=UTF-8")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Cookie", cookie)
                .header("token", token)
                .POST(HttpRequest.BodyPublishers.ofString(
                        body,
                        StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(
                            StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("禅道网页评论请求已中断", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException("无法通过禅道网页接口写入测试备注");
        }
        String responseBody = response.body() == null
                ? ""
                : response.body();
        if (response.statusCode() >= 400
                || responseBody.contains("user-login")
                || responseBody.contains("用户登录")) {
            throw new DomainException(
                    "禅道网页评论会话已失效，请重新登录后重试");
        }
    }

    @Override
    public boolean hasBugComment(
            String baseUrl,
            String token,
            String remoteBugId,
            String marker) {
        JsonNode current = request(
                "GET",
                apiBase(baseUrl) + "/bugs/" + remoteBugId,
                token,
                null);
        return hasBugComment(current, marker);
    }

    @Override
    public List<UploadedBugFile> uploadBugFiles(
            String baseUrl,
            String token,
            String remoteBugId,
            List<UploadFile> files) {
        if (files == null || files.isEmpty()) return List.of();
        List<UploadedBugFile> uploaded = new ArrayList<>(files.size());
        for (UploadFile file : files) {
            JsonNode response;
            try {
                response = uploadBugFile(
                        baseUrl,
                        token,
                        remoteBugId,
                        file);
            } catch (DomainException exception) {
                throw new DomainException(
                        "测试截图 " + safeFilename(file.filename())
                                + " 上传失败：" + exception.getMessage(),
                        exception);
            }
            String id = response.path("id").asText(
                    response.path("data").path("id").asText(""));
            String rawUrl = response.path("url").asText(
                    response.path("data").path("url").asText(""));
            if (id.isBlank() && rawUrl.isBlank()) {
                throw new DomainException("禅道上未返回测试截图地址");
            }
            uploaded.add(new UploadedBugFile(
                    id,
                    file.filename(),
                    uploadedFileUrl(
                            baseUrl,
                            id,
                            file.filename(),
                            rawUrl)));
        }
        return List.copyOf(uploaded);
    }

    private JsonNode uploadBugFile(
            String baseUrl,
            String token,
            String remoteBugId,
            UploadFile file) {
        if (file.content() == null || file.content().length == 0) {
            throw new DomainException("测试截图内容为空");
        }
        if (file.content().length > MAX_MEDIA_BYTES) {
            throw new DomainException("单张测试截图不能超过 10MB");
        }
        String contentType = file.contentType() == null
                ? ""
                : file.contentType().trim().toLowerCase();
        if (!contentType.startsWith("image/")) {
            throw new DomainException("只能上传图片格式的测试截图");
        }

        String cookie = cookieHeader(mediaCookies.get(token));
        if (cookie.isBlank()) {
            throw new DomainException(
                    "禅道网页会话已失效，请重新登录后再上传测试截图");
        }
        DomainException lastFormatError = null;
        for (String field : List.of("imgFile", "files", "file")) {
            String boundary = "----WorkCove" + UUID.randomUUID();
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            writeMultipartFile(
                    body,
                    boundary,
                    field,
                    safeFilename(file.filename()),
                    contentType,
                    file.content());
            writeUtf8(body, "--" + boundary + "--\r\n");
            String uid = "wc" + UUID.randomUUID()
                    .toString()
                    .replace("-", "");
            String uploadUrl = baseUrl.replaceAll("/+$", "")
                    + "/file-ajaxUpload-"
                    + uid
                    + "-bug-"
                    + URLEncoder.encode(remoteBugId, StandardCharsets.UTF_8)
                    + ".html?field="
                    + field
                    + "&dir=image";
            HttpResponse<String> response = sendBytes(
                    "POST",
                    uploadUrl,
                    token,
                    body.toByteArray(),
                    "multipart/form-data; boundary=" + boundary,
                    baseUrl.replaceAll("/+$", "")
                            + "/bug-view-"
                            + URLEncoder.encode(
                                    remoteBugId,
                                    StandardCharsets.UTF_8)
                            + ".html");
            try {
                JsonNode uploaded = parseResponse(response);
                int error = uploaded.path("error").asInt(0);
                if (error == 0
                        && !uploaded.path("url").asText("").isBlank()) {
                    return uploaded;
                }
                String message = errorText(uploaded);
                DomainException failure = new DomainException(
                        message.isEmpty()
                                ? "禅道编辑器未返回测试截图地址"
                                : message);
                if (isFileFormatFailure(message)) {
                    lastFormatError = failure;
                    continue;
                }
                throw failure;
            } catch (DomainException exception) {
                if (response.statusCode() == 403
                        || "Not allowed".equalsIgnoreCase(
                        exception.getMessage().trim())) {
                    throw new DomainException(
                            "禅道编辑器拒绝上传测试截图，请确认当前账号可在 Bug 备注中上传图片后重试");
                }
                if (isFileFormatFailure(exception.getMessage())) {
                    lastFormatError = exception;
                    continue;
                }
                throw exception;
            }
        }
        throw lastFormatError == null
                ? new DomainException("禅道编辑器未返回测试截图地址")
                : lastFormatError;
    }

    private static boolean isFileFormatFailure(String message) {
        String value = message == null ? "" : message;
        return value.contains("文件格式")
                || value.toLowerCase(Locale.ROOT).contains("file format");
    }

    private static void writeMultipartField(
            ByteArrayOutputStream body,
            String boundary,
            String name,
            String value) {
        writeUtf8(body, "--" + boundary + "\r\n");
        writeUtf8(
                body,
                "Content-Disposition: form-data; name=\""
                        + name + "\"\r\n\r\n");
        writeUtf8(body, value + "\r\n");
    }

    private static void writeMultipartFile(
            ByteArrayOutputStream body,
            String boundary,
            String field,
            String filename,
            String contentType,
            byte[] content) {
        writeUtf8(body, "--" + boundary + "\r\n");
        writeUtf8(
                body,
                "Content-Disposition: form-data; name=\""
                        + field + "\"; filename=\""
                        + filename + "\"\r\n");
        writeUtf8(body, "Content-Type: " + contentType + "\r\n\r\n");
        body.writeBytes(content);
        writeUtf8(body, "\r\n");
    }

    private static void writeUtf8(
            ByteArrayOutputStream body,
            String value) {
        body.writeBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String safeFilename(String value) {
        String filename = value == null ? "screenshot.png" : value;
        return filename
                .replace("\\", "_")
                .replace("/", "_")
                .replace("\"", "_")
                .replace("\r", "")
                .replace("\n", "");
    }

    private static String absoluteUploadUrl(
            String baseUrl,
            String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) return "";
        try {
            URI base = URI.create(
                    baseUrl.endsWith("/") ? baseUrl : baseUrl + "/");
            return base.resolve(rawUrl).toString();
        } catch (IllegalArgumentException exception) {
            return rawUrl;
        }
    }

    static String uploadedFileUrl(
            String baseUrl,
            String id,
            String filename,
            String rawUrl) {
        String directUrl = absoluteUploadUrl(baseUrl, rawUrl);
        if (!directUrl.isBlank()) return directUrl;
        String fileId = id == null
                ? ""
                : id.replaceAll("[^A-Za-z0-9_-]", "");
        if (fileId.isBlank()) return "";
        String extension = "";
        String safeName = safeFilename(filename);
        int separator = safeName.lastIndexOf('.');
        if (separator >= 0 && separator < safeName.length() - 1) {
            String candidate = safeName.substring(separator + 1)
                    .toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z0-9]", "");
            if (candidate.length() <= 10) {
                extension = "." + candidate;
            }
        }
        if (!fileId.matches(".*\\.[A-Za-z0-9]{1,10}$")) {
            fileId += extension;
        }
        return baseUrl.replaceAll("/+$", "")
                + "/file-read-"
                + fileId;
    }

    private static boolean hasBugComment(
            JsonNode bugResponse,
            String marker) {
        for (JsonNode action : bugResponse.path("actions")) {
            if (action.path("comment").asText("").contains(marker)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public MediaFile fetchMedia(
            String baseUrl,
            String token,
            String remoteBugId,
            String source) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(ZentaoBaseUrl.resolveAsset(baseUrl, source))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "image/*")
                .header("X-Requested-With", "XMLHttpRequest");
        if (remoteBugId != null && !remoteBugId.isBlank()) {
            builder.header(
                    "Referer",
                    ZentaoBaseUrl.normalize(baseUrl)
                            + "/bug-view-"
                            + URLEncoder.encode(
                                    remoteBugId,
                                    StandardCharsets.UTF_8)
                            + ".html");
        }
        if (token != null && !token.isBlank()) {
            builder.header("token", token);
            String cookie = cookieHeader(mediaCookies.get(token));
            if (!cookie.isBlank()) {
                builder.header("Cookie", cookie);
            }
        }

        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(
                    builder.method(
                            "GET",
                            HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("禅道附件请求已中断", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException("无法读取禅道附件");
        }
        if (response.statusCode() != 200) {
            throw new DomainException("禅道附件需要重新登录或无权访问");
        }
        if (response.body().length == 0
                || response.body().length > MAX_MEDIA_BYTES) {
            throw new DomainException("禅道附件为空或超过 10MB");
        }
        String contentType = response.headers()
                .firstValue("Content-Type")
                .orElse("")
                .split(";", 2)[0]
                .trim()
                .toLowerCase();
        if (!contentType.startsWith("image/")
                && !"application/octet-stream".equals(contentType)) {
            throw new DomainException("禅道附件不是可预览的图片");
        }
        if ("application/octet-stream".equals(contentType)) {
            contentType = inferImageType(source);
        }
        return new MediaFile(
                response.body(),
                contentType);
    }

    private JsonNode request(
            String method,
            String url,
            String token,
            JsonNode body) {
        return parseResponse(send(
                method,
                url,
                token,
                body,
                "application/json"));
    }

    private HttpResponse<String> send(
            String method,
            String url,
            String token,
            JsonNode body,
            String accept) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", accept);
        if (token != null && !token.isBlank()) {
            builder.header("token", token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
            builder.method(
                    method,
                    HttpRequest.BodyPublishers.ofString(
                            body.toString(),
                            StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        try {
            return httpClient.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("禅道请求已中断", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException("无法连接禅道，请检查地址和网络");
        }
    }

    private HttpResponse<String> sendBytes(
            String method,
            String url,
            String token,
            byte[] body,
            String contentType,
            String referer) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Accept", "application/json")
                .header("Content-Type", contentType)
                .header("X-Requested-With", "XMLHttpRequest");
        if (referer != null && !referer.isBlank()) {
            builder.header("Referer", referer);
        }
        if (token != null && !token.isBlank()) {
            builder.header("token", token);
            String cookie = cookieHeader(mediaCookies.get(token));
            if (!cookie.isBlank()) builder.header("Cookie", cookie);
        }
        builder.method(method, HttpRequest.BodyPublishers.ofByteArray(body));
        try {
            return httpClient.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString(
                            StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("禅道请求已中断", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException("无法上传测试截图到禅道");
        }
    }

    private JsonNode parseResponse(HttpResponse<String> response) {
        JsonNode root;
        try {
            root = objectMapper.readTree(response.body());
        } catch (IOException exception) {
            throw new DomainException(
                    response.statusCode() >= 400
                            ? "禅道接口返回 HTTP " + response.statusCode()
                            : "禅道接口返回了无法识别的数据");
        }
        String status = root.path("status").asText("");
        if (status.isEmpty()) {
            status = root.path("result").asText("");
        }
        if (response.statusCode() >= 400
                || (!status.isEmpty()
                && !"success".equalsIgnoreCase(status)
                && !"ok".equalsIgnoreCase(status))) {
            String message = errorText(root);
            throw new DomainException(message.isEmpty()
                    ? "禅道接口请求失败"
                    : message);
        }
        return root;
    }

    private static String errorText(JsonNode root) {
        for (String field : List.of("reason", "message", "error")) {
            JsonNode value = root.path(field);
            if (value.isValueNode()) {
                String text = value.asText("").trim();
                if (!text.isEmpty()) return text;
            }
            if (value.isObject() || value.isArray()) {
                String nested = firstTextValue(value);
                if (!nested.isEmpty()) return nested;
            }
        }
        return "";
    }

    private static String firstTextValue(JsonNode node) {
        if (node.isValueNode()) {
            return node.asText("").trim();
        }
        if (node.isObject()) {
            var fields = node.fields();
            while (fields.hasNext()) {
                String value = firstTextValue(fields.next().getValue());
                if (!value.isEmpty()) return value;
            }
        }
        if (node.isArray()) {
            for (JsonNode value : node) {
                String text = firstTextValue(value);
                if (!text.isEmpty()) return text;
            }
        }
        return "";
    }

    private Map<String, String> loginWebSession(
            String baseUrl,
            String username,
            String password) {
        String normalizedBase = ZentaoBaseUrl.normalize(baseUrl);
        Map<String, String> cookies = new LinkedHashMap<>();
        HttpResponse<String> refresh;
        try {
            refresh = httpClient.send(
                    HttpRequest.newBuilder()
                            .uri(URI.create(
                                    normalizedBase
                                            + "/user-refreshRandom.html"))
                            .timeout(Duration.ofSeconds(20))
                            .header("Accept", "text/plain, */*")
                            .header(
                                    "X-Requested-With",
                                    "XMLHttpRequest")
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString(
                            StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "禅道网页登录请求已中断",
                    exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException(
                    "无法建立禅道网页登录会话");
        }
        rememberCookies(cookies, refresh);
        String random = refresh.body() == null
                ? ""
                : refresh.body().trim();
        if (refresh.statusCode() >= 400
                || !random.matches("\\d{4,16}")) {
            throw new DomainException(
                    "禅道网页登录会话初始化失败，请检查访问地址");
        }

        String form = "account="
                + URLEncoder.encode(
                        username == null ? "" : username,
                        StandardCharsets.UTF_8)
                + "&password="
                + md5Hex(md5Hex(password == null ? "" : password)
                        + random)
                + "&passwordStrength=3"
                + "&keepLogin=0"
                + "&verifyRand="
                + URLEncoder.encode(random, StandardCharsets.UTF_8)
                + "&referer="
                + URLEncoder.encode(
                        normalizedBase + "/",
                        StandardCharsets.UTF_8)
                + "&captcha=";
        HttpResponse<String> login;
        try {
            login = httpClient.send(
                    HttpRequest.newBuilder()
                            .uri(URI.create(
                                    normalizedBase
                                            + "/user-login.json"))
                            .timeout(Duration.ofSeconds(30))
                            .header(
                                    "Accept",
                                    "application/json, text/javascript, */*; q=0.01")
                            .header(
                                    "X-Requested-With",
                                    "XMLHttpRequest")
                            .header(
                                    "Cookie",
                                    cookieHeader(cookies))
                            .header(
                                    "Referer",
                                    normalizedBase + "/user-login.html")
                            .header(
                                    "Content-Type",
                                    "application/x-www-form-urlencoded; charset=UTF-8")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    form,
                                    StandardCharsets.UTF_8))
                            .build(),
                    HttpResponse.BodyHandlers.ofString(
                            StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "禅道网页登录请求已中断",
                    exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DomainException(
                    "无法建立禅道网页登录会话");
        }
        rememberCookies(cookies, login);
        JsonNode result = parseResponse(login);
        String status = result.path("status").asText(
                result.path("result").asText(""));
        if (!"success".equalsIgnoreCase(status)) {
            throw new DomainException(
                    "禅道网页登录失败，请检查账号验证码或登录权限");
        }
        return cookies;
    }

    private void verifyBuildBugLink(
            String baseUrl,
            String token,
            String remoteBuildId,
            List<String> remoteBugIds) {
        JsonNode root = request(
                "GET",
                apiBase(baseUrl)
                        + "/builds/"
                        + pathSegment(remoteBuildId, "禅道构建 ID 无效"),
                token,
                null);
        List<String> linkedBugIds = remoteIdList(
                root.path("build").path("bugs"));
        if (!linkedBugIds.containsAll(
                remoteBugIds.stream()
                        .filter(value -> value != null
                                && !value.isBlank())
                        .toList())) {
            throw new DomainException(
                    "禅道未确认构建与 Bug 的关联，请检查账号权限后重试");
        }
    }

    private void verifyBuildBugUnlink(
            String baseUrl,
            String token,
            String remoteBuildId,
            String remoteBugId) {
        JsonNode root = request(
                "GET",
                apiBase(baseUrl)
                        + "/builds/"
                        + pathSegment(remoteBuildId, "禅道构建 ID 无效"),
                token,
                null);
        List<String> linkedBugIds = remoteIdList(
                root.path("build").path("bugs"));
        if (linkedBugIds.contains(remoteBugId)) {
            throw new DomainException(
                    "禅道未确认构建与 Bug 的取消关联，请检查账号权限后重试");
        }
    }

    private static void rememberCookies(
            Map<String, String> cookies,
            HttpResponse<?> response) {
        for (String rawCookie : response.headers().allValues("Set-Cookie")) {
            if (rawCookie == null || rawCookie.isBlank()) continue;
            String pair = rawCookie.split(";", 2)[0].trim();
            int separator = pair.indexOf('=');
            if (separator <= 0) continue;
            cookies.put(
                    pair.substring(0, separator),
                    pair.substring(separator + 1));
        }
    }

    private static String pathSegment(
            String value,
            String errorMessage) {
        if (value == null || !value.matches("\\d{1,18}")) {
            throw new DomainException(errorMessage);
        }
        return value;
    }

    private static String md5Hex(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("MD5")
                            .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "当前 JDK 不支持禅道登录密码摘要",
                    exception);
        }
    }

    private static String cookieHeader(Map<String, String> cookies) {
        if (cookies == null || cookies.isEmpty()) return "";
        return cookies.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(java.util.stream.Collectors.joining("; "));
    }

    private static String cookieHeader(List<String> cookies) {
        if (cookies == null || cookies.isEmpty()) return "";
        List<String> pairs = new ArrayList<>();
        for (String cookie : cookies) {
            if (cookie == null || cookie.isBlank()) continue;
            String pair = cookie.split(";", 2)[0].trim();
            if (!pair.isEmpty()) pairs.add(pair);
        }
        return String.join("; ", pairs);
    }

    private static String inferImageType(String source) {
        String value = source.toLowerCase();
        if (value.endsWith(".png")) return "image/png";
        if (value.endsWith(".jpg") || value.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (value.endsWith(".gif")) return "image/gif";
        if (value.endsWith(".webp")) return "image/webp";
        if (value.endsWith(".svg")) return "image/svg+xml";
        throw new DomainException("禅道附件不是可预览的图片");
    }

    private String apiBase(String rawBaseUrl) {
        return ZentaoBaseUrl.normalize(rawBaseUrl) + "/api.php/v2";
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText("");
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            String value = text(node, field).trim();
            if (!value.isEmpty()) return value;
        }
        return "";
    }

    private static JsonNode firstArray(JsonNode root, String... fields) {
        for (String field : fields) {
            JsonNode value = root.path(field);
            if (value.isArray()) return value;
        }
        return null;
    }

    private static List<String> remoteIdList(JsonNode value) {
        if (value == null || value.isNull()) return List.of();
        List<String> ids = new ArrayList<>();
        if (value.isArray()) {
            for (JsonNode item : value) {
                String id = item.isObject()
                        ? firstText(item, "id", "bug", "value")
                        : item.asText("").trim();
                if (!id.isEmpty()) ids.add(id);
            }
        } else {
            String raw = value.asText("").trim();
            if (!raw.isEmpty()) {
                for (String id : raw.split("[,，\\s]+")) {
                    if (!id.isBlank()) ids.add(id.trim());
                }
            }
        }
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    private static JsonNode responseNode(JsonNode root, String field) {
        JsonNode value = root.path(field);
        return value.isObject() ? value : root.path("data");
    }

    private static String responseId(JsonNode root) {
        String id = firstText(root, "id", "ID");
        if (!id.isEmpty()) return id;
        for (String field : List.of("data", "build", "testtask")) {
            id = firstText(root.path(field), "id", "ID");
            if (!id.isEmpty()) return id;
        }
        return "";
    }

    private static void putId(
            ObjectNode body,
            String field,
            String value) {
        if (value != null && value.matches("\\d{1,18}")) {
            body.put(field, Long.parseLong(value));
        } else {
            body.put(field, value == null ? "" : value);
        }
    }

    private static boolean booleanValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) return false;
        return value.asBoolean()
                || "1".equals(value.asText())
                || "true".equalsIgnoreCase(value.asText());
    }
}
