# 8小时工作台 架构与分包

## 1. 分层原则

参考 Regent 的模块边界，但缩小到个人工作台需要的范围：

```text
workcove-boot
├── workcove-interfaces
├── workcove-infrastructure
└── workcove-core
    └── workcove-commons
```

依赖只能向下：

- `workcove-core` 只包含纯 Java 的 `domain` 与 `application`。
- `workcove-infrastructure` 实现 `core` 定义的仓储和端口。
- `workcove-interfaces` 只调用 `core` 的应用服务，不直接访问 Mapper。
- `workcove-boot` 是唯一允许完成全部 Spring 装配的模块。
- `workcove-commons` 只放共享异常等基础构件，不依赖任何框架。

`ModuleBoundaryTest` 使用 ArchUnit 检查领域层和应用层不依赖 Spring、MyBatis、Servlet。

## 2. 身份上下文

```text
identity/
├── domain/
│   ├── model/          User、AuthSession、EmailVerificationCode 等
│   ├── port/           密码、验证码、会话令牌与邮件发送端口
│   └── repository/     User、AuthSession、EmailVerificationCode 仓储
├── application/
│   ├── command/        AuthService、EmailVerificationService
│   └── query/          登录用户与会话凭证
├── infrastructure/
│   ├── persistence/    MyBatis 用户、会话、验证码仓储
│   ├── security/       PBKDF2、SHA-256 验证码与会话令牌
│   └── mail/           SMTP 发送器与本地日志发送器
└── interfaces/
    ├── dto/            注册、登录与用户响应
    └── rest/           AuthController 与会话 Cookie 逻辑
```

验证码默认使用 `workcove.mail.mode=log` 输出到后端日志；配置 SMTP 后切换为
`workcove.mail.mode=smtp`。数据库只保存验证码和会话令牌的 SHA-256 摘要。

## 3. 数据库

MySQL schema：`workcove`

当前迁移：

- `V1__identity_foundation.sql`
  - `app_user`
  - `auth_session`
  - `email_verification_code`
- `V2__managed_server.sql`
  - `managed_server`
- `V3__managed_server_host_key.sql`
  - 首次连接后保存 SSH 主机密钥算法、指纹与公钥
- `V9__vault.sql`
  - `vault_entry`
  - `vault_unlock_session`
  - `vault_passkey`
  - `vault_webauthn_challenge`
- `V10__vault_categories.sql`
  - `vault_category`
- `V13__mail_accounts.sql`
  - `mail_account`
- `V17__test_environments.sql`
  - `test_environment`
- `V18__zentao_bug_confirmed.sql`
  - `zentao_bug.confirmed`
- `V24__jenkins_connections.sql`
  - `jenkins_connection`
- `V25__jenkins_project_filter.sql`
  - `jenkins_connection.project_filter`
- `V27__jenkins_view_scope.sql`
  - `jenkins_connection.view_name`
- `V34__managed_server_architecture.sql`
  - `managed_server.inventory_architecture`
- `V35__transfer_test_foundation.sql`
  - `transfer_test_config`
  - `transfer_test_run`
- `V37__transfer_test_admin_old_password.sql`
  - `transfer_test_config.admin_old_password_ciphertext`

结构只通过 Flyway 演进。已执行的 `V` 脚本不修改，只能追加新版本。

## 4. Web 工程

```text
workcove-web/src/
├── api/                 HTTP 出口，按领域拆分
├── components/
│   ├── ui/              基础视觉组件（按钮、输入框、字段、分段控件等）
│   └── business/        业务组件
├── router/
├── services/            尚未迁移到后端的本地能力
├── stores/              Pinia 状态
├── styles/              tokens.css + global.css
├── types/               前端契约类型
└── views/               页面级组件
```

前端设计令牌集中在 `workcove-web/src/styles/tokens.css`，页面和业务组件必须遵循
[Web 前端样式规范](doc/开发规范/Web前端样式规范.md)。新增通用视觉控件先落
`components/ui/`，业务页面只负责组合和布局。

当前 `services/localAuth.ts` 是界面阶段的本地方案，等身份接口完成后删除，
登录状态统一改由 `/api/auth/me` 和后端 HttpOnly Cookie 驱动。

## 5. 桌面壳

`workcove-desktop` 使用 Electron，开启：

- `contextIsolation: true`
- `nodeIntegration: false`
- `sandbox: true`

窗口控制通过 preload 的有限桥接调用，不向页面暴露 Node.js。

开发版和客户端版必须保持独立：

- 开发版连接 Vite `localhost:32581`、后端 `8790` 和 MySQL `workcove`。
- 客户端版加载本机后端同源页面 `127.0.0.1:8890`，使用 MySQL `workcove_client`。
- Electron 用户目录、持久化 partition 和认证 Cookie 名称均按运行模式分开，禁止共享。
- 客户端内置精简 JRE、后端依赖库和瘦 JAR；Runtime 增量包只包含瘦 JAR、前端资源和版本清单。
- Runtime 更新必须校验 SHA-256，安装后只有在客户端成功加载时才能确认为健康，否则下次启动回滚。

## 6. 本地系统集成

目录选择和 IDE 启动属于宿主系统能力，不放业务页面直接执行：

- 网页模式的目录选择走 `DirectoryPicker` 端口，由 `MacDirectoryPicker` 在 infrastructure 层调用 macOS 原生目录对话框。
- 服务器密码使用 AES-GCM 加密后写入 `managed_server`，列表接口不返回密码或密文。
- 8小时工作台内置 SSH 终端使用 `SshTerminalGateway`，由 `sshj` 实现；浏览器只通过 WebSocket 传输终端输入输出，不接触服务器密码。
- 8小时工作台内置 SFTP 使用 `SftpGateway`，支持列目录、上传、下载、新建目录和删除；单文件传输上限为 200MB。
- SSH/SFTP 首次连接采用 TOFU 规则记录主机公钥和 SHA-256 指纹。后续指纹不一致时立即中止连接，避免静默接受主机变化。
- SSH WebSocket 握手校验 Origin、登录 Cookie、服务器 ID 与终端尺寸；REST SFTP 写操作校验登录 Cookie 和 `X-WorkCove-Action` 请求头。
- 服务器页面不展示第三方客户端入口，内置 SSH 与 SFTP 是当前唯一操作路径。
- 目录选择接口位于 `development/interfaces/rest`，必须校验登录 Cookie 和 `X-WorkCove-Action` 请求头。
- 邮件中心通过 Jakarta Mail 连接用户自己的 IMAP 和 SMTP 服务；同步时只抓取最近 200 封邮件头并写入 MySQL，列表和目录后续优先从缓存查询。
- 打开邮件时按需抓取正文、收件人和附件信息，并回填 MySQL；再次打开同一封邮件时直接读取缓存。
- 邮件列表提供回复、回复全部、转发、已读状态、星标、移动到目录、导出、删除和目录全部已读；写信窗口通过 SMTP 发送经过白名单清理的 HTML 与纯文本正文。
- 顶部铃铛会在当前工作空间内轻量检查各邮箱收件箱的最新未读邮件；首次检查只建立基线，后续新增未读邮件形成站内通知，点击通知进入邮件页面。邮件通知快照和已读状态按登录用户保存在本地状态中。
- 邮箱账号按用户和工作空间隔离，密码使用 AES-GCM 加密；账号列表只返回连接参数和“是否已有密码”，不回传密码或密文。
- 邮件 HTML 在浏览器端经过白名单清理后，使用无脚本、无表单、无同源权限的沙箱 iframe 渲染；保留邮件自身表格、样式和远程图片，图片与链接使用 `no-referrer`，链接只在新窗口打开，避免邮件内容破坏工作台布局。
- Git 仓库状态通过 `GitRepositoryGateway` 读取；分支、提交历史和工作区操作统一走受控命令白名单，不接受任意 shell 或任意 Git 参数。状态命令最长 8 秒，Fetch、Pull、Push 等网络操作最长 120 秒，输出上限为 1MB。
- Jenkins 连接按用户和工作空间保存在 `jenkins_connection`，密码或 API Token 使用
  AES-GCM 加密。项目、动态参数、构建记录、排队和执行状态通过 Jenkins REST API
  读取；构建触发只接受 Jenkins 项目已声明的参数，日志返回前会脱敏并限制长度。
- 转测配置按禅道项目、用户和工作空间隔离，FTP、授权平台和设备管理员凭据使用
  AES-GCM 加密。转测运行记录绑定禅道构建与测试服务器，先启动 Jenkins 打包，再按
  Jenkins 构建日期从 FTP 选择完整安装包，排除 `_upgrade.tar.gz`。安装包上传到服务器
  后执行包内 `deploy/install.sh`，安装成功停留在设备密码初始化阶段，后续授权、自动化
  和报告继续使用同一转测运行记录。
- Git 合并冲突由前端展示冲突文件，并可创建带仓库目录的 Codex 会话处理；Codex 不自动提交，继续合并和强制删除分支均需用户确认。
- 代码评审通过 `GitRepositoryGateway.reviewContext` 计算 `merge-base`、提交范围和
  `numstat` 差异及变更文件清单，只接受受控分支引用和起始提交；不会修改工作区。
  前端把分支范围和只读约束写入 Codex 初审提示，要求返回结构化 XML/JSON 结果。
  解析失败、任务失败、高风险文件或阻断问题都会保守地进入人工审核，且认证、权限、
  安全、数据库迁移和发布配置等文件会由前端补充为人工项，不能自动判定通过。
- 代码评审记录按用户和工作空间保存在现有 `user-state` 中，最多 300 条；人工备注、
  问题确认/误报和转交状态属于本地工作流数据。已完成的有效评审才能作为增量基线，
  失败、运行中或修复中的记录不能跳过未完成的代码范围；零差异范围不会发起初审。
  转交 Codex 只允许修改当前工作目录，不自动提交，完成后由用户提交改动再等待复审。
- Codex 普通任务默认停留在当前工作目录的当前分支，提示词会明确禁止创建、切换分支或
  worktree；只有用户通过输入框“+”中的“新增分支开发”为下一次任务指定分支时，
  才允许从当前 HEAD 创建并切换到该分支。
- 工作台任务编辑弹框支持粘贴截图和上传图片、文件，附件元数据随任务保存；交给
  Codex 执行时按任务带入对应附件，后端重启后仍可从受控附件目录恢复。
- Codex Bug 测试会先选择工作空间内的测试环境；环境地址和用户名保存在
  `test_environment`，密码使用 AES-GCM 加密。普通列表只返回是否已有密码，
  手动输入或从密码库选择后保存；启动测试时通过专用 `no-store` 接口按需读取，
  测试任务持久化内容不保存密码。
- 禅道 Bug 同步会保存标题、严重程度、优先级、状态、创建者、创建日期、
  指派人和是否确认；未确认的激活 Bug 可以通过禅道 API v2 的确认接口回写。
- Electron 模式通过 preload 暴露的受限方法选择目录、打开目录和启动 IntelliJ IDEA。
- IDEA 只从固定候选路径或 `WORKCOVE_IDEA_PATH` 启动，不接受任意可执行文件或命令参数。
- 工作目录中的“关闭”只移除 8小时工作台元数据，不删除本地文件，也不结束 IDEA 进程。

## 7. 用户数据隔离

所有用户产生的数据必须带明确的用户归属：

- 后端用户数据表必须包含 `owner_id` 或 `user_id`，仓储查询和更新必须同时带当前登录用户 ID。
- 带 `workspace_id` 的业务数据，查询、更新和删除必须同时带当前登录用户 ID 与当前工作空间 ID；不得先按全局 ID 取出记录后再仅靠前端过滤。
- 工作空间切换时，前端业务 store 必须立即清空上一空间数据，并丢弃已经过期的异步响应，避免切换瞬间显示或写入上一空间内容。
- 服务器管理使用 `owner_id`；SSH、SFTP 和第三方打开入口都从当前登录会话取得用户 ID，跨用户访问返回“服务器不存在或无权访问”。
- SSH、SFTP、数据库、测试环境、Codex 附件、日历、邮件、密码库、禅道、部署和服务器记录均按用户与工作空间双重校验。
- 浏览器本地数据统一通过 `services/userScopedStorage.ts`，以规范化邮箱作为用户命名空间。
- 个人资料、网址分类、网址、点击量、应用快捷方式、本地工作目录、工作空间和随笔均使用该作用域。
- 主题和全局字体偏好按用户分别保存；字体支持苹方、MiSans、思源黑体、冬青黑体、霞鹜文楷、思源宋体、Codex Inter 和 Avenir，远程开源中文字体首次选择时按需加载。登录页默认主题和“上次登录邮箱”属于设备级偏好，不包含用户业务数据。
- `pnpm check:isolation` 会阻止绕过统一作用域直接新增全局 `localStorage` 读写。
- 预览账号使用独立命名空间，不与真实账号共享数据。

## 8. 密码库安全

- 密码条目使用 AES-GCM 加密后写入 `vault_entry`，列表接口只返回名称、用户名、分类、网址和备注。
- 密码明文通过按需接口单独读取，响应设置 `Cache-Control: no-store`，不进入列表、URL、日志或前端持久化。
- 保险库解锁支持 8小时工作台登录密码和 WebAuthn 平台认证；Touch ID 建议通过 `http://localhost:32581` 使用。
- WebAuthn 注册和验证挑战为一次性、两分钟有效，Origin 与 RP ID 必须在服务端白名单和校验范围内。
- 验证成功后签发独立 HttpOnly、SameSite Strict、路径限定 `/api/vault` 的五分钟解锁 Cookie。
- 密码分类按用户独立保存在 `vault_category`；分类重命名、删除迁移和条目查询都同时校验 `owner_id`。
- 所有条目查询、修改和删除都同时使用当前登录用户 ID 与保险库解锁会话；跨用户或过期会话一律拒绝。
