<div align="center">

<img src="./docs/logo.svg" alt="LDQ Remote Logo" width="88" />

# LDQ 远程

**跨平台远程桌面 · Android iOS 风格界面 · 双模式串流 / RDP · P2P 与自建中继**

[![Android](https://img.shields.io/badge/Android-0.6.46-0F766E?style=flat-square)](./releases/ldq-remote-v0.6.46-android-arm64.apk)
[![FreeRDP](https://img.shields.io/badge/FreeRDP-3.35.0-0F766E?style=flat-square)](#双模式远控)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg?style=flat-square)](./LICENSE)
[![Platforms](https://img.shields.io/badge/Platforms-Android%20%7C%20Windows%20%7C%20macOS%20%7C%20Linux%20Relay-black?style=flat-square)](#从源码构建)

</div>

<p align="center">
  <img src="./docs/images/banner.png" alt="LDQ 远程 Android 客户端界面预览" width="100%" />
</p>

## 项目简介

**LDQ 远程** 是一套面向个人与自建节点场景的跨平台远程桌面方案，包含 **Android 客户端**、**Windows 客户端**、**macOS 客户端** 与 **Linux 中转服务端**。

本仓库基于上游 [LDQONJ/ldq-remote](https://github.com/LDQONJ/ldq-remote) 维护，当前主要迭代 **Android 客户端**：全面换装 iOS 风格界面，重构设备页、设备详情页、添加设备流程与会话控制面板，并将 FreeRDP 升级至 **3.35.0**；已同步上游 **v0.3.9** 的远程终端、连接前验证、P2P 预热与打洞强度、流量计费策略等改动。

> [!IMPORTANT]
> **合规使用提示**：本项目仅用于个人设备远控、授权技术支持与跨端协作等合法场景，**严禁将本项目源码、构建产物或公共 P2P 节点用于电信网络诈骗、未经授权接入或控制他人设备等任何违法违规活动**。详见文末[合规使用与免责声明](#合规使用与免责声明)。

---

## 界面预览

| 设备详情 | 设备详情（深色） | 添加远程主机 | 会话控制面板 |
| :---: | :---: | :---: | :---: |
| <img src="./docs/images/screenshots/device-detail.png" width="200" alt="设备详情页" /> | <img src="./docs/images/screenshots/device-detail-dark.png" width="200" alt="深色设备详情页" /> | <img src="./docs/images/screenshots/add-host.png" width="200" alt="添加远程主机页" /> | <img src="./docs/images/screenshots/session-panel.png" width="200" alt="会话控制面板" /> |
| 封面与快捷入口合并为单卡片 | 深色主题 | 连接、画面与操作集中配置 | 快捷键与常用设置一屏直达 |

| 云节点管理 | 网络与线路 | 更多设置 | 我的 |
| :---: | :---: | :---: | :---: |
| <img src="./docs/images/screenshots/cloud-nodes.png" width="200" alt="云节点管理页" /> | <img src="./docs/images/screenshots/network-editor.png" width="200" alt="网络与线路页" /> | <img src="./docs/images/screenshots/more-settings.png" width="200" alt="更多设置页" /> | <img src="./docs/images/screenshots/profile.png" width="200" alt="我的页面" /> |
| 支持多节点、自建节点与节点同步 | RDP / 串流、P2P / 中继 / 直连 | 音频、麦克风、摄像头、SD 卡重定向等 | 纯控制端：扫码、配对码与手动添加主机 |

---

## 功能亮点

### Android 端界面与交互

- **iOS 风格设计系统**：卡片、分节标签、胶囊按钮与细开关统一视觉，默认深色主题并适配浅色模式。
- **设备详情页**：顶部封面与 3×3 快捷入口合并为单卡片，点击「进入桌面」或快捷入口即可直达显示画质、键鼠触控、安全隐私、网络线路、终端、文件传输、端口映射、P2P 设置与更多设置。
- **纯控制端定位**：Android 客户端只用于远控其他设备，已完整移除本机被控端、本机配对码与被控权限入口；扫码配对、输入配对码与手动添加主机统一收进「我的」页面，网络策略、外观设置与版本更新同页管理。
- **会话控制面板**：快捷设置直接覆盖分辨率、缩放、线路、编码、画质与状态监控开关，常用操作不必进入多级菜单；其余设置统一收口到设备详情页。
- **整套设置集中到设备详情**：显示画质、键鼠触控、安全隐私、网络线路、文件传输与更多设置都在设备详情页完成配置，会话面板只保留常见快捷项。

### 双模式远控

- **RDP 模式**：基于 **FreeRDP 3.35.0**，适合传统 Windows 远程桌面，支持 Windows 账号密码登录与自动解锁/锁定。
- **串流模式**：低延迟视频串流，Android 端使用 MediaCodec H.264 硬解，支持虚拟显示器、隐私屏与扩展副屏。
- **连接方式**：优先 UDP P2P 打洞直连，打洞失败自动回落自建中继；也支持局域网/虚拟局域网直连与 RDP 直连。设备详情页可配置空闲隧道预热策略与 P2P 打洞强度。
- **虚拟局域网**：自动发现并连接 Easytier、Tailscale 等组网工具中的设备。
- **外设重定向**：支持音频、麦克风、摄像头与 SD 卡重定向（不同远控模式的支持范围以客户端内实际选项为准）。
- **丰富操控**：全键盘快捷键接管、物理鼠标沉浸模式、全屏触控板、Windows 原生触控手势、Windows 原生手写笔（悬停 / 压感 / 侧键橡皮擦）。
- **远控辅助**：多显示器切换、隐私屏、无线副屏、悬浮小窗贴边与双击缩放、仅观看模式。
- **远程终端**：无需进入画面串流即可使用被控端命令行，支持后台保活与多端同步，并针对 TUI 程序优化输入体验。
- **网络与安全策略**：支持连接前验证、录屏授权前身份验证，以及自动识别/始终开启/关闭三档流量计费模式。
- **文件与网络**：双向文件访问与传输、双向端口转发。

### 安全性

- **SPAKE2 零知识配对**：通过「二维码」或「配对码」完成设备配对，自动交换强随机房间密钥并下发主机配置。
- **mTLS 双向证书指纹锁定**：主机与客户端各自持久化 TLS 身份证书，默认启用严格白名单模式，未绑定指纹的设备在 TLS 握手阶段直接拒绝。
- **服务端隐身防护**：中转服务端支持 HMAC-SHA256 鉴权、180 秒窗口防重放缓存与连续失败 IP 静默拉黑机制，防止未授权扫描与重放攻击。

---

## 下载与安装

### Android 客户端

- **最新版本**：v0.6.46（arm64-v8a，纯控制端，基于上游 v0.3.9）
- **APK 下载**：[ldq-remote-v0.6.46-android-arm64.apk](./releases/ldq-remote-v0.6.46-android-arm64.apk)
- **文件大小**：82,069,207 字节
- **SHA-256**：`C8AEC5CA60A4820FB87610D3BBE5F39B750802682EC72EEFD991EF4F387A5171`

### 快速上手

1. **安装 APK**：安装后按页面引导授予所需权限。
2. **被控端上线**：在 Windows / macOS 被控设备上启动服务端并打开配对入口，展示二维码或配对码（Android 客户端仅作为控制端）。
3. **添加设备**：控制端进入「我的」，选择「扫码配对」「输入配对码」或「手动添加主机」。
4. **开始远控**：配对完成后设备会出现在「我的设备」列表，进入设备详情页点击「进入桌面」即可连接。
5. **自建中转（可选）**：跨网或严格 NAT 环境下，可在「云节点」中添加自建中转服务端，或保持 P2P 直连优先。

Windows / macOS 客户端与 Linux Relay 可从源码构建，Windows / macOS 预编译包可查看上游仓库 [LDQONJ/ldq-remote Releases](https://github.com/LDQONJ/ldq-remote/releases)。

### 自建中转服务端（可选）

中转服务端用于跨网配对与严格 NAT 下的回落转发；能 P2P 直连时，画面流量不经过中转。

- 源码目录：`tools/ldq-remote-service`
- 部署脚本：`tools/deploy/install-relay.sh`
- 默认端口：`34880/udp`、`34881/udp`（云服务器需在安全组放行）

```powershell
# 本地构建 Linux 中转服务端
./tools/build.ps1 -Target linux-amd64
```

安装完成后可使用 `ldq-relay status / config / restart / logs / upgrade` 管理服务；小内存节点可通过 `ldq-relay config --p2p-only` 仅启用 P2P 打洞协调。

---

## 架构概览

```mermaid
flowchart LR
  subgraph Client["控制端（Android / Windows / macOS）"]
    UI["Android 客户端"]
    Viewer-Windows["Windows 客户端"]
    Viewer-macOS["macOS 客户端"]
  end

  subgraph Net["中转服务端（UDP 双栈 + QUIC）"]
    Relay["Linux 中继与打洞服务\n(ldq-remote-relay)"]
  end

  subgraph Host["Windows / macOS 被控端"]
    Svc["ldq-remote-service\n(后台常驻服务)"]
    Streamer["ldq-remote-streamer\n(Windows / macOS 串流捕获)"]
    RDP["Windows RDP"]
  end

  Client <-->|"配对 / 中转"| Relay
  Relay <-->|"注册 / 中转"| Svc
  Client <-->|"打洞后 P2P 直连优先"| Svc
  Svc <--> Streamer
  Svc <--> RDP
```

---

## 仓库结构

```text
.
├── app/                              # Android 客户端源码
├── docs/
│   ├── logo.svg                      # 项目 Logo
│   └── images/
│       ├── banner.png                # README 横幅
│       └── screenshots/              # Android 客户端界面截图
├── gradle/                           # Android Gradle 依赖目录与 Wrapper
├── releases/                         # 已构建的发行版 APK
├── tools/
│   ├── build.ps1                     # 全平台统一构建脚本
│   ├── ci/                           # 发布清单生成、macOS 打包签名脚本与测试
│   ├── deploy/                       # Linux 中转服务部署脚本
│   ├── installer/                    # Windows Inno Setup 6 安装包脚本
│   ├── ldq-remote/                   # Windows / macOS Wails 桌面控制台
│   ├── ldq-remote-service/           # Go 核心隧道、打洞、中继、配对、副屏与 Android JNI
│   ├── ldq-remote-streamer/          # Windows C++ 串流捕获、编码、音频与输入注入服务端
│   ├── ldq-remote-streamer-macos/    # macOS Swift/ObjC 原生串流支持
│   ├── ldq-remote-viewer/            # Windows C++ 远控窗口
│   └── p2p-probe/                    # 独立 P2P / NAT 类型探测工具
├── .github/workflows/                # CI 与多端发布流水线
├── VERSION                           # 默认基准版本号文件
├── versions.json                     # 各端独立版本号清单
├── THIRD_PARTY_NOTICES.md            # 第三方开源库与驱动许可声明
└── LICENSE                           # GNU GPLv3 开源协议
```

---

## 从源码构建

项目提供统一构建脚本 [tools/build.ps1](./tools/build.ps1)，构建产物位于 `dist/`：

- **Linux Relay**（Go 1.26+）
  ```powershell
  ./tools/build.ps1 -Target linux-amd64
  ./tools/build.ps1 -Target linux-arm64
  ```
- **Windows 客户端与被控端**（Go 1.26+、MSVC x64 / ARM64 使用 Zig C++ 工具链、Inno Setup 6、7-Zip）
  ```powershell
  ./tools/build.ps1 -Target windows-amd64
  ./tools/build.ps1 -Target windows-arm64
  ```
- **Android 客户端**（JDK 17、Android SDK + NDK `27.2.12479018`、Go 1.26+）
  ```powershell
  ./tools/build.ps1 -Target android-arm64 -AndroidVariant release
  ```

Android 端也可以直接使用 Gradle 构建（需先配置好 `local.properties`、JDK 17 与原生库）：

```powershell
./gradlew.bat :app:assembleRelease
```

更多分端发布与清单逻辑可参考 [.github/workflows/release.yml](./.github/workflows/release.yml)。

---

## 合规使用与免责声明

1. **合法授权原则**：**LDQ 远程** 定位为个人自用的跨平台远程桌面与跨端协同工具，所有被控端均需经设备所有者知情、主动配对及系统权限明确授权后方可使用。
2. **严禁违法用途**：严禁任何人使用本项目的源代码、编译产物、文档或相关网络节点从事以下行为：
   - 电信网络诈骗、诱导或胁迫他人开启屏幕共享、远程控制；
   - 未经设备所有者明确授权，擅自访问、控制、窃取他人计算机或移动设备数据；
   - 任何违反使用者所在地法律法规的网络活动。
3. **责任边界**：本项目源代码依照 GPLv3 协议向公众开源开放，上游项目作者与本仓库维护者无法对第三方自行编译、修改、部署或使用的行为进行实质控制。任何个人或组织因违规使用本项目或第三方私有节点所产生的一切法律责任与后果，均由实际部署及使用者自行承担。
4. **公共 P2P 节点服务说明**：
   - 公共 P2P 节点默认仅用于双端 P2P 穿透打洞协调，不提供大流量画面、文件转发中继；长期使用建议通过自建中继接入。
   - 如发现任何房间、设备或 IP 存在涉嫌诈骗、恶意扫描或违规滥用行为，维护者有权在不另行通知的情况下封禁其接入，并保留相关运行日志。
5. **违规 / 滥用反馈**：如发现有人利用本项目的公共节点或分发内容从事违法违规活动，请通过 GitHub Issue 反馈，核实后将及时处置。

---

## 开源协议与第三方声明

- 本仓库包含的上游源代码及自有修改遵循 **GNU General Public License v3.0 (GPLv3)** 许可协议发布，详见 [LICENSE](./LICENSE)。
- 项目集成或随包分发的第三方库与驱动（包括 FreeRDP、FFmpeg、OpenSSL、quic-go、Wails、Parsec VDD、MttVDD 等）各自保留其原有许可条款，详见 [THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md)。其中 `windows-amd64` 安装包内置的 Parsec Virtual Display Driver 属于专有闭源组件，不受 GPLv3 授权，再分发前请留意对应说明。