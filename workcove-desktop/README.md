# 8小时工作台 Desktop

Electron 桌面壳。开发版与客户端版使用独立的端口、Cookie、Electron 用户目录和 MySQL schema，可以同时运行。

## 开发版

开发版连接 Vite 与仓库内开发后端：

- 前端：`http://127.0.0.1:32581`
- 后端：`http://127.0.0.1:8790`
- MySQL：`workcove`
- Electron 用户目录：`com.pydlove.workcove.dev`

```bash
pnpm install
pnpm start
```

可通过 `WORKCOVE_WEB_URL` 覆盖开发前端地址。

## 客户端版

客户端内置精简 JRE、后端依赖库、瘦 JAR 和前端静态资源：

- 客户端入口：`http://127.0.0.1:8890`
- MySQL：`workcove_client`
- Electron 用户目录：`com.pydlove.workcove`
- Cookie：`workcove_client_session` / `workcove_client_vault`

首次安装前，需要由 MySQL 管理员执行一次：

```bash
./deploy/local/setup-client-db.sh
```

脚本会创建 `workcove_client` 并授权给现有 `workcove_app` 账号。也
可以直接执行 `deploy/mysql/setup-client-db.sql`。

客户端包沿用本机已有的 `~/.workcove/config.key` 解密数据库和邮件配置。
如果换到另一台 Mac，需要同时提供匹配的主密钥，不能只复制 `.app`。

## 标准化客户端发布

客户端发布必须由用户在当前对话中明确授权。普通开发任务只更新研发
环境，不得在功能完成或测试通过后自动发布客户端。未获得授权的任务
不得执行 `build:release`、`build:runtime` 或 `publish:local`。

发布统一使用下面的命令，不要再手工拼接构建和安装步骤：

```bash
# 只构建和验证，不安装、不重启客户端、不发布
pnpm release:client -- --dry-run

# 用户明确授权后的完整发布
WORKCOVE_CLIENT_UPDATE_APPROVED=1 \
  pnpm release:client -- --user-approved

# Electron 壳、preload 或内置依赖变化时，发布完整客户端
WORKCOVE_CLIENT_UPDATE_APPROVED=1 \
  pnpm release:client -- --user-approved --full

# 新增数据库迁移时也必须发布完整客户端
# 增量 Runtime 不包含 Flyway 迁移，发布脚本会直接拒绝
```

脚本会自动计算下一个发布码，也可以显式指定更高版本：

```bash
WORKCOVE_CLIENT_UPDATE_APPROVED=1 \
  pnpm release:client -- \
  --user-approved \
  --release-code=R100B090 \
  --notes="修复修改密码接口"
```

一次发布依次完成：

1. `git diff --check`、桌面端测试、前端测试、全部 Maven 测试。
2. 构建 Runtime，校验版本、发布码、SHA-256、归档结构和后端必需类。
3. 禁止重复或回退发布码，禁止 Mapper、迁移脚本在增量 JAR 中重复。
4. 安装 Runtime，退出并重启客户端，等待后端报告新版本。
5. 冒烟检查健康状态、数据库、客户端后端服务和关键 API 路由。
6. 先发布 Runtime 文件，最后原子替换 `latest.json`，避免客户端看到
   清单但下载不到对应包。
7. 任一步失败都会恢复 Runtime 状态和发布信息，并重新打开旧版客户端。

`publish:local` 仍保留为底层脚本，但必须带双重授权参数。正常发布不
直接调用它。

产物位于 `dist/`：

- `WorkCove-<version>-<releaseCode>-macOS-<arch>.dmg`
- `WorkCove-<version>-<releaseCode>-runtime.zip`
- `latest.json`

完整客户端包含 JRE 和后端依赖。普通升级的 Runtime 包含前端资源、
合并业务类后的 `workcove-boot.jar` 和版本清单，通常约 1-3MB。

## 增量升级

客户端启动后会从自身本机后端读取 `/api/release/latest`，并在发现更高发布码时提示更新。Runtime 下载后会校验 SHA-256，解压到：

```text
~/Library/Application Support/com.pydlove.workcove/runtime/releases
```

新 Runtime 启动或接口验证失败时会自动回滚。Java、Electron 或后端
依赖库发生变化时，需要发布新的完整客户端壳；网页、业务类和接口代码
变化使用标准化的 `release:client` 增量发布。

如果更新文件放在远程服务器，可创建：

```text
~/Library/Application Support/com.pydlove.workcove/update-source.json
```

```json
{
  "manifestUrl": "https://example.com/workcove/latest.json"
}
```

也可通过 `WORKCOVE_UPDATE_MANIFEST_URL` 覆盖。未配置时使用本机后端更新目录。

## 本地开发集成

- “工作目录”中的目录选择使用 macOS 原生目录对话框。
- “IDEA”操作会查找本机 `IntelliJ IDEA.app`，按项目目录启动 IDE。
- 非标准安装位置可通过 `WORKCOVE_IDEA_PATH` 指定 IDEA 可执行文件。
- 当前“关闭”表示从 8小时工作台工作目录列表移除，不删除项目文件，也不结束已经运行的 IDEA 进程。
