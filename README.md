# 全能解析 AllInOneParser · macOS 版

**粘贴分享链接，直接高速下载 —— 全能解析的 macOS 桌面版**

网盘：夸克 / UC / 迅雷 / 百度 / 139 / 123 / 115 / 光鸭 / 蓝奏云 / 蓝奏云优享版；
视频：哔哩哔哩 / 小红书 / 抖音 / 微博 / 快手 / AcFun / Pixiv；另支持磁力 / BT 种子 / ed2k 等 P2P 链接。
Range 分片并发 + 断点续传，B 站高清自动合轨。

[![Release](https://img.shields.io/github/v/release/Quan912/allinone-parser?style=flat-square&label=release&color=4C8BF5)](https://github.com/Quan912/allinone-parser/releases/latest)
[![License](https://img.shields.io/badge/license-AGPL--3.0-blue?style=flat-square)](./LICENSE)
[![Platform](https://img.shields.io/badge/platform-macOS%20arm64-111111?style=flat-square&logo=apple&logoColor=white)](#-构建)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Compose%20Multiplatform-Desktop-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/lp/compose-multiplatform/)

[下载最新版](https://github.com/Quan912/allinone-parser/releases/latest) · [功能](docs/FEATURES.md) · [使用](docs/USAGE.md) · [构建](docs/BUILD.md) · [本机构建](docs/LOCAL-MACOS-BUILD.md) · [开源协议](#-致谢与开源协议)

---

## 📦 下载

| 平台 | 文件 | 说明 |
| --- | --- | --- |
| macOS (Apple Silicon) | `AllInOneParser-1.3.6.dmg` | 原生 arm64，拖入「应用程序」即可 |

1. 从 [Releases](https://github.com/Quan912/allinone-parser/releases/latest) 下载 DMG
2. 打开 DMG → 拖入「应用程序」
3. **首次打开**若提示「无法验证开发者」（当前未签名公证）：**右键 → 打开**
4. 首次一键导入浏览器 Cookie 会弹 Keychain 授权框 → 点「**始终允许**」

---

## ✨ 功能

**网盘下载**　夸克 / UC / 迅雷 / 百度 / 139 / 123 / 115 / 光鸭 / 蓝奏云（含优享版），以及 GitHub 仓库、账号、文件直链。

**视频解析**　抖音 / 快手 / 微博 / 小红书 / 哔哩哔哩 / AcFun / Pixiv，解析后直接入队下载。

**P2P 下载**　磁力 / BT 种子 / ed2k，内置 Gopeed 内核，支持 Tracker 管理与订阅源。

**多账号**　网盘与视频平台均支持多账号（主账号 / 备注），登录凭证加密存本机，可导出加密备份换机恢复。

**内嵌登录**　JCEF（Chromium 内核）直载网盘登录页，Cookie 自动检测与跨域接管。

**浏览器插件桥**　仓库 `browser-extension/` 内的 Chrome / Edge 扩展（Manifest V3）嗅探网页资源并把下载接管到应用，支持一键「归还浏览器下载」；扩展与应用通过本机回环 HTTP + 随机 token 通信。

**原生体验**　系统原生文件对话框（`osascript` + `choose folder/file`）、托盘通知、菜单栏应用名、单实例锁。

---

## 🔧 本仓库的 macOS 适配（Quan912）

本仓库在上游 macOS 移植版基础上，由 [Quan912](https://github.com/Quan912) 维护以下改动：

| 提交 | 内容 |
| --- | --- |
| `feat(macOS)` | 适配 Mac 启动流程、原生对话框、JCEF 生命周期与下载交互；重做全套应用图标（16~1024 全尺寸层）；补充 Gopeed WebSeed UA 补丁 |
| `perf(download)` | 文件夹任务列表改为按行懒加载，修复上千文件卡顿 |
| `fix(download)` | 清洗浏览器插件 Cookie 中的非 ASCII 头值；修复断点续传时弹性分片重叠 |
| `feat(P2P)` | 本地种子优先、Tracker 源保留与刷新、引擎端口配置 |

其余功能、网盘协议与下载内核沿用上游实现，差异清单见 `docs/UPSTREAM-DIFF.md`。

---

## 🛠 构建

### macOS 本机构建

```bash
git clone https://github.com/Quan912/allinone-parser.git
cd allinone-parser
bash scripts/setup-macos-runtime.sh     # 下载带 IME 修复的 JBR 21 到 .gradle 缓存
./gradlew :desktop:run                   # 开发运行
./gradlew :desktop:packageDmg           # 打包 DMG
```

产物位于 `desktop/build/compose/binaries/main/dmg/`。详细步骤见 [docs/BUILD.md](docs/BUILD.md) 与 [docs/LOCAL-MACOS-BUILD.md](docs/LOCAL-MACOS-BUILD.md)。

### Gopeed 下载内核

P2P（磁力 / BT / ed2k）依赖 Gopeed 内核，**内核二进制不随仓库分发**：应用首次使用 P2P 时会自动下载 `macos-arm64` 内核并做 ad-hoc 签名。若需对上游 Gopeed 打补丁，改动位于 `scripts/gopeed/`；从 Gopeed 二进制中提取随包 Web 资源的工具位于 `tools/extract_gopeed_web_assets.py`。

---

## 🙏 致谢与开源协议

本项目以 **GNU AGPL-3.0** 协议开源，许可证全文见 [LICENSE](./LICENSE)，第三方组件声明见 [THIRD-PARTY-NOTICES](desktop/resources/common/THIRD-PARTY-NOTICES)。

本项目基于以下开源项目移植与集成，版权归原作者所有：

- **[tidain/YunX-Desktop](https://github.com/tidain/YunX-Desktop)** —— Windows 桌面版（源于安卓版 [CYQawa/YunX](https://github.com/CYQawa/YunX)），本仓库的绝大部分功能代码来源
- **[chnpenn/YunX-Desktop-For-Mac](https://github.com/chnpenn/YunX-Desktop-For-Mac)** —— macOS 移植版基础
- **[GopeedLab/gopeed](https://github.com/GopeedLab/gopeed)** —— P2P 下载内核（GPL-3.0）
- **FFmpeg / JBR / JCEF / Compose Multiplatform** 等第三方依赖，见 `THIRD-PARTY-NOTICES`

若你使用了本项目的代码，请同样以 AGPL-3.0 开放源代码。

---

## ⚠️ 免责声明

1. 本项目仅供个人学习、研究与交流使用，使用者需自行承担全部后果。
2. 下载内容的版权归原作者所有，请于下载后 24 小时内删除。
3. 使用本应用产生的任何后果由使用者自行承担，开发者不承担由此引起的任何责任。
