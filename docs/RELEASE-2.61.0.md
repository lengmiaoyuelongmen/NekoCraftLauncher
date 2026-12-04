# Neko Craft Launcher 2.61.0

> 设置里加了「测试登录线路」：一键看清微软三条主机通不通、当前用的是哪条代理。
> 另外把 CDS 归档这条线**用数据结案**——不划算，不做。

## 安装包

| 文件 | 说明 |
|---|---|
| `NekoCraftLauncher-2.61.0.exe` | **安装版**：jpackage/WiX，静默参数 `/quiet` |
| `NekoCraftLauncher-2.61.0-win64.zip` | 免安装版；支持就地更新、回退与备份管理 |
| `NekoCraftLauncher-2.61.0-Features.pdf` / `.docx` | 功能预览（图文版） |
| `SHA256SUMS.txt` / `verify.txt` / `neko-codesign.cer` | 校验与签名材料 |

## 1. 测试登录线路（设置 → 管理）

点一下就会：

- 逐个探测 `login.microsoftonline.com` / `login.live.com` / 世纪互联主机（各 5~6 秒超时）；
- 每行给出 ✅/❌、耗时和结果（`HTTP 200` 或具体异常）；
- 顶部先告诉你**当前实际用的代理**：`127.0.0.1:10801` / `跟随 Windows 系统代理` / `直连（未使用代理）`；
- 结尾给结论：至少一条通 → 正版登录应能进行；全不通 → 先检查代理软件。

这样「登录失败」到底是代理没开、线路被封、还是账号问题，一眼能分清。

## 2. 捷径：不动账号也能验证代理是否生效

`AuthLineProbe.probe()` 用和登录完全相同的 HTTP 客户端（继承 `java.net.useSystemProxies`），
所以它通了，登录的网络层就一定通。

## 3. CDS 归档：结案（不做）

上次记录「归档生成失败」，这轮把根因查清了：

1. 报错原文：`-XX:ArchiveClassesAtExit is unsupported when base CDS archive is not loaded`
   —— jlink 出来的运行时没有基础归档；
2. 用 `jlink --generate-cds-archive` 重建（99.4 MB）后，归档**能生成了**（11 MB，日志 `Dumping shared data`）；
3. 但实测收益为零：

| 配置 | 3 次 | 平均 |
|---|---|---|
| 精简运行时 + CDS | 1871 / 2229 / 1875 | 1992 ms |
| 精简运行时（无 CDS） | 1950 / 1884 / 1899 | 1911 ms |

原因写在日志里：`Skipping … Signed JAR` —— 我们的 jar 是签过名的，**签名类不允许进归档**，
而平台类早已被基础归档覆盖。所以 CDS 对签名的启动器没有价值，**本轮终止这条线**，不再投入。

## 4. i18n

线路自检相关文案全部入 key（`settings.authProbe.*`），基线维持 **2159**。

## 交付

- **354 项单测全绿**，无头冒烟六页全过，编译 0 告警
- 打包守卫 `check-version.ps1` 通过：`PASS: 代码与打包产物版本一致（2.61.0）`
- 打包首帧（`java -jar`）本轮 1983 ms
- exe（安装包 + 便携壳）均带 DigiCert 时间戳

## 校验

```
f8487164f4f95c9de6ee0c013e4737738a33d71575ff586b4b80d5baae6f08ab  NekoCraftLauncher-2.61.0.exe
5aa59ce5bcaf3e1a8f716c38ceadfd71cdb366287c3d2c0f2dd9648adfde5458  NekoCraftLauncher-2.61.0-win64.zip
a0aff9f46f7d26a93c2eea0c4914f8277364fb3cafe46cc48366a64157d5b0ca  NekoCraftLauncher-2.61.0-Features.pdf
c659a1cf3e4811e9bfee7f5e80e30d91ae6f692330be9117bc7254d6214eb601  NekoCraftLauncher-2.61.0-Features.docx
41bdc7658bd42ee52d59d81ccd541597b7deac9e600715ab23327227a73cdb89  neko-codesign.cer
72a3c1b32012ccc765dda855320234f98d1bfbef60b56bc3a52f241ce1a52626  verify.txt
```
