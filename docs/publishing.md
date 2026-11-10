# CI 与自动发布

目标仓库：`lhy512103/Mekanism-Config-Card-Upgrades`；CurseForge 项目：`1516529`。本轮不配置 Modrinth。

## 已配置的流水线

- `CI`：main push、PR、手动运行；Java 17 构建、库存断言编译、发布脚本测试、材料和选区合约测试，保存构建附件；PR 不获得发布密钥。
- `Tag Release`：推送 `v*` tag，或手动输入已存在 tag；构建重混淆主 JAR，提取该版本 CHANGELOG 的 English + 中文段，创建/更新 GitHub Release 并附主 JAR。
- `Sync Release to CurseForge`：由 Tag Release 显式调用；也监听 Release `published` / `edited`，支持手动输入 tag 补同步。

使用显式 `workflow_call`，不依赖 GITHUB_TOKEN 创建 Release 后再触发事件（GitHub 通常抑制这种递归触发）。并发发布按 tag 排队，不中途取消正在上传的任务。

## 仓库密钥

Settings → Secrets and variables → Actions：

- `CURSEFORGE_TOKEN`：CurseForge **作者 Upload API token**，不是第三方查询用的 x-api-key。本仓库已有同名 Secret，但不能读取或验证它的真实授权；第一次实际发布才能确认它对项目1516529有上传权限。
- GitHub Release 使用自动提供的 `GITHUB_TOKEN`，对应任务权限为 `contents: write`。

不要提交 token，也不要放进 CHANGELOG。未启用 Modrinth，不需要其 token。

## 首次新版本发布

**CurseForge 已有 1.5.0（file ID 8093792），不要再把本轮新代码发布成另一个 1.5.0。** 自动化拒绝在无回执时首次上传 `<=1.5.0` 的历史版本。下一次建议使用1.5.1；此处未自动修改项目版本，也未创建任何 tag。

1. 将 `gradle.properties` 的 `mod_version` 改为新版本，例如 `1.5.1`。
2. 在 CHANGELOG 加入唯一的 `## 1.5.1` 段，先完整 `### English`，再完整 `### 中文`，各自有序列表；脚本不会复制其他版本内容，也不会把 Unreleased 标题带入正文。
3. 提交并推送 main，确认 CI 通过。
4. 创建 tag 指向该提交，然后推送：

```bash
git tag v1.5.1
git push origin v1.5.1
```

Tag 版本必须与属性文件、JAR 内 `mods.toml` 的版本一致。Release 的正文来自 tag 所在提交的 CHANGELOG，不是最新 main 的其他版本日志。预发布 tag 如 `v1.5.1-beta.1` 会创建 GitHub prerelease、上传 CurseForge beta。

## 强制附件门槛

CurseForge 同步不会直接拿工作区构建目录冒充 Release 附件：

1. 重新读取 GitHub Release；拒绝 draft 和空正文。
2. 必须存在名称为 `mekccupgrades-<版本>.jar`、状态为 uploaded、大小大于零的附件。
3. 下载该附件，验证 ZIP 完整性、模组 ID、内部版本、class 文件，拒绝源码 JAR 和泄漏的 BG2 占位类。
4. 首发使用 multipart 的 `file` **实际二进制**和 `metadata.changelog` **Release 正文**一起提交。

没有主 JAR、仅上传sources、版本不一致都会失败，且不会调用 CurseForge 发布接口。后加附件不保证触发 release edited；补上传后可手动运行同步工作流。

## 更新正文与重跑

- 在 GitHub 编辑 Release 正文会触发同步；仍会先下载、验证同一个 JAR，然后调用 CurseForge `update-file` 更新该文件说明，不重复创建版本。
- 成功首发后，Release 附件会包含 `curseforge-publication.json`，记录项目、tag、JAR SHA-256 和 CF file ID。请勿删除。
- GitHub Release 同时保存 `release-build.json`（提交SHA与原JAR哈希）。同tag重跑复用经回执验证的原附件，不用带新ZIP时间戳的重建产物替换它；tag移动或附件哈希改变会失败。无构建回执的历史Release需要人工核验后接管。
- 已发布二进制视为不可变：CurseForge回执中的JAR哈希不同则拒绝同步；代码变化应发布新版本。发布后的Release若丢失JAR必须恢复原附件，而不是用新构建补写。
- 当前只有 tag push 会构建；单纯编辑 Release 不会重新构建附件，只同步现有说明和经验证的附件。

## 超时/中断恢复（防重复上传）

首发之前先上传 `curseforge-publication-pending.json` 到 GitHub。若CF已接受上传但响应丢失，或回执保存失败，重跑会停止而不是再次上传。

1. 先检查 CurseForge 项目文件列表和工作流日志/`curseforge-recovery-*` artifact。
2. 若已上传，核对平台文件与GitHub主JAR字节完全一致，取file ID；从恢复artifact取成功回执，或按pending中的project/tag/sha256补 `file_id`，将文件命名为 `curseforge-publication.json` 并上传到同一Release。
3. 若确认CF根本没收到文件，才删除pending附件并手动重跑同步。
4. 有成功回执时优先更新已存在文件；残留pending可手动删除。不得凭猜测删pending重传。

已有历史CF文件也可以经人工校验相同JAR后补成功回执以纳入正文同步；不要为不同二进制伪造回执。

## 验证边界

本地单元测试不连接CF；新工作流推main只触发CI，不触发实际发版。GitHub/CF的上传权限、平台审核和实机功能需首次新版本发布后确认。CF收到文件后仍可能进入平台审核。

依据：[GitHub GITHUB_TOKEN事件行为](https://docs.github.com/en/actions/concepts/security/github_token)、[CurseForge Upload / File Management API](https://support.curseforge.com/en/support/solutions/articles/9000197321-curseforge-upload-api)。
