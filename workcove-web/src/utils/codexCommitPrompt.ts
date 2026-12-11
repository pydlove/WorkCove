export function buildCodexCommitPrompt(repository: {
  name: string
  path: string
}) {
  return [
    '【Git 提交任务】',
    `项目：${repository.name}`,
    `仓库路径：${repository.path}`,
    '',
    '这是一个独立的本地提交流程。不要进行 Bug 检测，不要判断改动对应哪个 Bug、问题单或历史任务，也不要以“与当前任务无关”为理由停止提交。',
    '1. 先检查当前分支、工作区状态和实际 diff；如果存在未解决的合并冲突，停止并说明冲突文件。',
    '2. 不得因为同时存在多个功能、多个 Bug 范围的改动、无法追溯改动所属任务或工作区不干净而停止提交。',
    '3. 只排除已确认包含明文密码、令牌、私钥等敏感凭据的文件，或明确属于缓存、临时文件且不应入库的产物。不要仅凭文件名、目录名、“环境配置”字样或 Bug 编号猜测并排除文件。',
    '4. 暂存所有剩余的当前改动，包括看起来与本会话无关的功能改动或已跟踪的环境配置文件；然后创建一次本地提交。',
    '5. 根据实际 diff 和最近提交记录理解仓库的 commit message 规范，自行生成简洁、准确、可追溯的提交说明；不要照抄本提示词，也不要询问用户提交说明。',
    '6. 本地提交成功后先 fetch 远端更新当前分支：有 upstream 时优先使用 `git pull --rebase`；没有 upstream 但存在 `origin/<当前分支名>` 时 fetch 后 rebase 到该远端分支。只更新当前分支，不要切换分支，不要主动合并或 rebase 其他分支。',
    '7. 更新成功后执行普通 `git push`。如果远端还没有当前分支，使用 `git push -u origin <当前分支名>`。禁止 force push。',
    '8. 如果当前分支是 `main`、`master` 或 `develop`，完成本地提交后不要 push，报告保护分支阻塞。',
    '9. 更新出现冲突、远端拒绝或其他异常时，停止该仓库后续网络操作；如果 rebase/merge 正在进行，先安全终止更新并恢复到本地提交后的状态。保留本地提交，不要 reset、amend 或强制覆盖远端。',
    '10. 完成后报告：提交哈希、提交说明、变更文件、更新来源、push 结果、远端分支和验证结果。如果排除过文件，只说明确认过的排除原因。',
  ].join('\n')
}

export function buildCodexBatchCommitPrompt(
  repositories: Array<{
    name: string
    path: string
  }>,
) {
  if (repositories.length <= 1) {
    return buildCodexCommitPrompt(
      repositories[0] ?? { name: '当前项目', path: '' },
    )
  }
  return [
    '【Git 批量提交任务】',
    `本次共选择 ${repositories.length} 个仓库：`,
    ...repositories.map(
      (repository, index) =>
        `${index + 1}. ${repository.name}：${repository.path}`,
    ),
    '',
    '请逐个仓库执行独立提交，不要只处理当前工作目录。',
    '1. 对每个仓库使用 `git -C <仓库路径>` 检查当前分支、工作区状态和实际 diff。',
    '2. 如果某个仓库没有改动，标记为“无改动，已跳过”并继续处理其他仓库。',
    '3. 如果某个仓库存在未解决的合并冲突，跳过该仓库并继续处理其他仓库，最后报告失败原因。',
    '4. 不得因为存在多个功能、多个 Bug 范围、无法追溯改动所属任务或工作区不干净而停止提交。',
    '5. 只排除已确认包含明文密码、令牌、私钥等敏感凭据的文件，或明确属于缓存、临时文件且不应入库的产物。不要仅凭文件名、目录名、“环境配置”字样或 Bug 编号猜测排除文件。',
    '6. 对每个有改动的仓库，暂存该仓库所有剩余的当前改动，并根据实际 diff 和最近提交格式分别生成一次本地提交。',
    '7. 每个仓库提交成功后先 fetch 更新当前分支：有 upstream 时优先使用 `git -C <仓库路径> pull --rebase`；没有 upstream 但存在 `origin/<当前分支名>` 时 fetch 后 rebase 到该远端分支。',
    '8. 各仓库更新成功后分别执行普通 `git push`。远端还没有当前分支时使用 `git push -u origin <当前分支名>`；禁止 force push。',
    '9. 分支为 `main`、`master` 或 `develop` 的仓库只允许本地提交，不执行 push，并报告保护分支阻塞。',
    '10. 各仓库相互独立：一个仓库冲突、更新失败或 push 被拒绝，不应阻止其他仓库继续。失败仓库保留本地提交；若 rebase/merge 正在进行，先安全终止并恢复，不要 reset、amend 或强制覆盖远端。',
    '11. 最后按仓库分别报告：提交哈希、提交说明、变更文件、更新来源、push 结果、远端分支和验证结果；无改动或失败也要明确说明。',
  ].join('\n')
}

export function buildCodexQuickCommitPrompt(repository: {
  name: string
  path: string
  remoteUrl?: string
}) {
  return [
    '【Git 分支约束】',
    '用户已通过 Git 仓库列表的“去提交”操作，明确授权 Codex 根据仓库状态选择合适分支，并完成提交、更新和 push。',
    `当前仓库：${repository.name}`,
    `仓库路径：${repository.path}`,
    repository.remoteUrl ? `远端地址：${repository.remoteUrl}` : '',
    '',
    '【分支选择要求】',
    '1. 先读取当前分支、全部本地/远端分支、工作区状态和实际 diff。',
    '2. 当前分支不是 main、master、develop 且工作区状态安全时，优先在当前分支提交。',
    '3. 当前分支是保护分支、处于 detached HEAD，或明显不适合承载本次提交时，从已有本地/远端分支中选择最匹配的功能分支；没有合适分支时，再基于当前 HEAD 创建语义清晰的新功能分支。',
    '4. 切换或创建分支前必须确认未提交改动不会丢失；不得使用 reset、checkout --force、clean -fd 等破坏性命令。',
    '5. 不得合并无关分支，不得删除、覆盖或重命名已有分支，不得操作 worktree。',
    '',
    '【Git 提交任务】',
    '1. 不进行 Bug 检测，不判断改动对应哪个 Bug 或历史任务，也不得以“改动与当前任务无关”为理由停止提交。',
    '2. 只排除已确认包含明文密码、令牌、私钥等敏感凭据的文件，或明确属于缓存、临时文件且不应入库的产物；不要仅凭文件名或目录名猜测排除。',
    '3. 暂存所有剩余当前改动，并根据实际 diff 和最近提交记录生成一次简洁、准确的本地提交。',
    '4. 提交成功后 fetch 远端并更新当前分支；有 upstream 时优先使用 `git pull --rebase`，没有 upstream 但存在 `origin/<当前分支名>` 时先 fetch 再 rebase 到该远端分支。',
    '5. 更新成功后执行普通 `git push`；远端没有当前分支时使用 `git push -u origin <当前分支名>`，禁止 force push。',
    '6. 如果发生冲突、rebase 失败或远端拒绝，保留本地提交并安全恢复；不要 reset、amend 或强制覆盖远端。',
    '7. 最后报告：选择的分支及原因、提交哈希、提交说明、变更文件、更新来源、push 结果和验证结果。',
  ]
    .filter(Boolean)
    .join('\n')
}
