# Neko Craft Launcher 2.62.0

> 针对你截图里的 `error.aspx?exrcode=1086`（微软验证页「暂时出现问题」）：现在**点开链接就把代码预填好**，
> 并且设备码过期会自动换新码，不用重新点登录。

## 安装包

| 文件 | 说明 |
|---|---|
| `NekoCraftLauncher-2.62.0.exe` | **安装版**：jpackage/WiX，静默参数 `/quiet` |
| `NekoCraftLauncher-2.62.0-win64.zip` | 免安装版；支持就地更新、回退与备份管理 |
| `NekoCraftLauncher-2.62.0-Features.pdf` / `.docx` | 功能预览（图文版） |
| `SHA256SUMS.txt` / `verify.txt` / `neko-codesign.cer` | 校验与签名材料 |

## 1. 代码预填链接（绕开 1086 那类页面问题）

微软的设备码页支持 `?otc=` 预填参数。现在申请到码之后：

- 浏览器直接打开 `https://www.microsoft.com/link?otc=XXXX-XXXX`，**代码已在输入框里**，点「允许访问」即可；
- 设备码面板多一个 **用代码打开** 按钮，遇到「暂时出现问题」时点它重新开一个干净的验证页；
- 日志同时打印这条直达链接，复制到任意浏览器都能用。

`MicrosoftAuth.linkWithCode()` 负责拼接，配了 3 条单测（追加参数、保留已有查询串、空值兜底）。

## 2. 设备码过期自动换码

之前设备码 15 分钟过期就整段登录失败。现在最多自动换 3 次新码：

```
♻ 设备码过期，正在换一个新码（第 1/3 次）…
🔑 输入代码: XXXX-XXXX   ← 面板会跟着刷新
```

连续 3 次都过期才报错，并提示检查系统时间（时间偏差会让微软拒绝设备码）。

## 3. 关于 1086 的说明（如实）

`error.aspx?exrcode=1086` 是**微软验证页自己报的服务端异常**，不是启动器发错请求：
常见于同一个 `uaid` 反复刷新、或该区域服务抖动。我们这边能做的两件事已经做了 ——
预填链接（少一步手工操作）与换码重试（页面状态重新开始）。如果仍然出现，请换浏览器/清缓存后再试，
或在面板上点「用代码打开」。

## 4. 顺带修复的发布流程问题

- tag 触发的 Release workflow 会与本地 `gh release create` 抢同一个资产名（422 already exists）
  → 已改为**仅手动触发**；
- 大资产上传偶发 HTTP/2 断连 → 发布改成「先建 release，再逐个上传 + 重试」，2.61.0/2.62.0 均一次成功。

## 交付

- **357 项单测全绿**（新增 3 条链接测试）；无头冒烟六页全过；架构守卫与版本守卫 PASS（2.62.0）
- exe（安装包 + 便携壳）均带 DigiCert 时间戳

## 校验

```
3750a5bb14dedb83994991a1c00a5d7c5173821ce5c4aa35b10929661625f313  NekoCraftLauncher-2.62.0.exe
ba0a0dff5a5b10b02b8d0d7be3ddb005afacf2024245ce75c013706e345ee81e  NekoCraftLauncher-2.62.0-win64.zip
eca41fc279a1948a8bd036df9403239a4da5223e9163629bccd6e26d19bbda8e  NekoCraftLauncher-2.62.0-Features.pdf
8991239ac4841143ec98a77c81986eab8b34f9bf9d0849af695cb0ee0622c053  NekoCraftLauncher-2.62.0-Features.docx
41bdc7658bd42ee52d59d81ccd541597b7deac9e600715ab23327227a73cdb89  neko-codesign.cer
093f027cd6446b3d07f687f1b15970dfeb7e8bc2be5323aba56c28d3c69fe6e7  verify.txt
```
