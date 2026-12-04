# Neko Craft Launcher 2.60.0

> 正版登录：**设备码自动进剪贴板**，并弹出专面板把代码摆到眼前；同时补上代理支持 ——
> 之前「浏览器能打开登录页、启动器却连不上微软」的根因就是 Java 没走系统代理。

## 安装包

| 文件 | 说明 |
|---|---|
| `NekoCraftLauncher-2.60.0.exe` | **安装版**：jpackage/WiX，静默参数 `/quiet` |
| `NekoCraftLauncher-2.60.0-win64.zip` | 免安装版；支持就地更新、回退与备份管理 |
| `NekoCraftLauncher-2.60.0-Features.pdf` / `.docx` | 功能预览（图文版） |
| `SHA256SUMS.txt` / `verify.txt` / `neko-codesign.cer` | 校验与签名材料 |

## 1. 代理：登录失败的真正原因

排查时发现本机 Windows 代理指向 `127.0.0.1:10801`，但 **Java 默认只直连**：
浏览器走系统代理能打开 `login.live.com`，启动器的 HTTP 客户端却直接连微软 → 超时/失败。

现在 `Launcher.main` 会在任何网络请求之前：

1. 若有 `HTTPS_PROXY` / `http_proxy` 环境变量 → 解析成 `https.proxyHost/Port`（含用户名密码）；
2. 没有显式代理时 → 设置 `java.net.useSystemProxies=true`，跟随 Windows 系统代理。

所以只要本机代理软件在运行，正版登录、更新检查、运行时下载都会自动走同一条线路。

## 2. 设备码自动复制 + 专面板

设备码流程最烦的是抄代码。现在：

- 申请到设备码后**立刻写入系统剪贴板**（JavaFX 剪贴板，失败退回 AWT），日志写「代码已复制到剪贴板，页面里直接 Ctrl+V」；
- 同时弹出「微软登录 · 输入代码」面板：大字显示代码，带 **再复制一次** 和 **打开登录页** 两个按钮；
- 登录成功 / 失败 / 取消时面板自动关闭，不会残留。

剪贴板写入是独立工具方法 `MicrosoftAuth.copyToClipboard(String)`，可在任意线程调用。

## 3. 版本守卫（防止再次出现「界面版本号不对」）

新增 `scripts/check-version.ps1` 并接进 `package-exe.ps1`：

- 读代码里的 `AppVersion.CURRENT`；
- 读打包产物 `app/NekoCraftLauncher.cfg` 的 `app-version` 与 `-Djpackage.app-version`；
- 三者必须一致，否则**打包直接失败**。

本次实测：`PASS: 代码与打包产物版本一致（2.60.0）`。

## 4. i18n

设备码相关文案全部入 key（`auth.code.*`、`auth.device.*`、`auth.done.*`），
基线维持 **2159**（新增的都是新文案，没有迁移旧条目）。

## 已知情况

- 录制这台机器时系统代理进程未运行（10801 端口不通），所以我**无法在这里跑通一次真实微软登录**；
  代码路径、剪贴板与面板都已就绪，需要你在代理可用的环境下点一次「正版登录」验证。
- 顺手记录：`release\installer` 已刷新为 2.60.0，exe 与便携壳均带 DigiCert 时间戳。

## 交付

- **354 项单测全绿**，无头冒烟六页全过，编译 0 告警
- 打包首帧（`java -jar` 路径）本轮实测 1763 ms，版本守卫通过

## 校验

```
9128f83f64a8707456d6120f0ca55cc6430fb60d29c7fc071395584c1a6b3e88  NekoCraftLauncher-2.60.0.exe
738f4850d2a1ce13bec2d5a087cda446952f4a3ea148b785feadc2b354f56e85  NekoCraftLauncher-2.60.0-win64.zip
615259a69399ebf68db97a32795a2e0f07c166478da05aed3b374fe3a2f16b5e  NekoCraftLauncher-2.60.0-Features.pdf
6276b7f130dc29e325279859579d9d2321dce80638e470385aa5d1ec27cbcb70  NekoCraftLauncher-2.60.0-Features.docx
41bdc7658bd42ee52d59d81ccd541597b7deac9e600715ab23327227a73cdb89  neko-codesign.cer
d66fc03eff5cec20aafa99dddee13f9b33a5550fa763a4fe5a299edcea82b83c  verify.txt
```
