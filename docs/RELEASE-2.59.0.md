# Neko Craft Launcher 2.59.0

> **修了一个真 bug：应用内版本号一直停在 2.39.0**（打包时用的是新版本号，界面里却显示旧的）。
> 另外：背包支持「无法破坏」、设置侧栏 10 条文案入 i18n，并且第一次量到了**打包后 exe 的真实启动耗时**。

## 安装包

| 文件 | 说明 |
|---|---|
| `NekoCraftLauncher-2.59.0.exe` | **安装版**：jpackage/WiX，静默参数 `/quiet` |
| `NekoCraftLauncher-2.59.0-win64.zip` | 免安装版；支持就地更新、回退与备份管理 |
| `NekoCraftLauncher-2.59.0-Features.pdf` / `.docx` | 功能预览（图文版） |
| `SHA256SUMS.txt` / `verify.txt` / `neko-codesign.cer` | 校验与签名材料 |

## 1. 版本号 bug（重要）

排查启动耗时的时候发现：`AppVersion.CURRENT` 停在 **2.39.0**，而 jpackage 用的是 `-AppVersion 2.59.0`。
也就是说之前几个版本的界面里显示的版本号是错的（打包参数对、代码常量没跟上）。

- 现在 `AppVersion.CURRENT = 2.59.0`，并实测打包后的 exe 写出的日志为 `2.59.0 first-frame=2621ms`；
- 以后每次发版都以「打包出的 exe 实际报告什么」为准，不再只看构建参数。

## 2. 首次量到「打包后」的启动耗时

以前所有首帧数字都是 `java -jar`（开发路径），和用户实际拿到的 exe 不一样。这版把计时同时写进
`game/startup-timing.log`（保留最近 20 行），于是能直接量打包产物：

| 运行方式 | 首帧 |
|---|---|
| `java -jar`（开发，全量 JDK） | 2211 ms |
| 打包后的 exe（app-image，自带精简运行时） | **2137 ~ 2621 ms** |

结论：**打包产物本来就比开发路径快**，之前的 3.2~4.6 秒是开发路径的数字，不该拿来当用户体感。

## 3. CDS 归档：数据成立，仍然落不了地（如实记录）

用 jlink 手工造了一个带 `java.exe` 的精简运行时（75.6 MB，含 mscapi / cryptoki，否则 Windows 根证书读不到）：

- 用它跑起来 1970~2410 ms，和打包产物同级；
- 但 `-XX:ArchiveClassesAtExit` 仍然生成不出归档（文件不存在），也就无法验证 `-Xshare` 的收益；
- 而换用完整 jlink 运行时会让安装包涨 ~25 MB。

所以**这轮不动打包方式**，只把「能量打包产物」这件事落地。CDS 要做得先解决归档生成失败，属于下一轮。

## 4. 背包：无法破坏

物品编辑弹窗新增 **无法破坏** 勾选框 → 写入 `tag.Unbreakable`（1/删除）。单测覆盖：设置、清除、其它槽位不受影响。

## 5. i18n

设置侧栏 12 个标签里 10 条入 key（启动/管理/联机/个性化/语言/杂项/软件信息/软件更新/反馈/查看日志），
基线 **2169 → 2159**。搜索关键词表保留中文——那是匹配用的词，不是界面文案。

## 交付与已知问题

- **354 项单测全绿**，无头冒烟六页全过，编译 0 告警
- 7 个 Release 资产齐全
- **已知**：本次签名的时间戳服务器（DigiCert）连不上，exe 只做了不带时间戳的签名 —— 签名本身有效，
  但证书过期后签名会失效。等网络恢复后可用 `scripts\sign-release.ps1` 重签。

## 校验

```
f816e494562969d5b6ec5dc0afb3662b3109a221be21c6bacb07dc3c1f8a4642  NekoCraftLauncher-2.59.0.exe
4aa3817c41b79cfe9325198ce6158bce6e14c19ab072556fb297ad3b00fc06fd  NekoCraftLauncher-2.59.0-win64.zip
d19389cd03d9408caf5d774511e028d87465de8fda16131bf6addbccca846363  NekoCraftLauncher-2.59.0-Features.pdf
3f38cd2871f1af8407140328a8cd5a2a7455a0c64591e7066bbfed6a2fc644df  NekoCraftLauncher-2.59.0-Features.docx
41bdc7658bd42ee52d59d81ccd541597b7deac9e600715ab23327227a73cdb89  neko-codesign.cer
0fb7190685c1955351f8c067e7476637c29a6bc012069bbee62639647da2580d  verify.txt
```
