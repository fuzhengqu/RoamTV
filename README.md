**简体中文** | [English](README.en.md)

![RoamTV：面向 Android TV 与 Google TV 的 Xray/V2Ray 代理客户端，右侧为遥控器按键说明](docs/assets/readme/hero-zh.svg)

RoamTV 是面向 **Android TV 和 Google TV** 的 Xray/V2Ray 代理客户端。导入你已有的节点或订阅，用遥控器完成选择、连接和排查；不需要手机式触控界面，也不需要额外的遥控 App。

RoamTV 不提供代理服务器、账号或 VPN 服务。你需要自备节点或订阅。

[![Release](https://img.shields.io/github/v/release/fuzhengqu/RoamTV?label=release&labelColor=0B1420&color=4FD1C5&logo=github)](https://github.com/fuzhengqu/RoamTV/releases)
[![API](https://img.shields.io/badge/API-26%2B-4FD1C5?labelColor=0B1420)](https://developer.android.com/about/versions/oreo)
[![Downloads](https://img.shields.io/github/downloads/fuzhengqu/RoamTV/total?label=downloads&labelColor=0B1420&color=4FD1C5&logo=github)](https://github.com/fuzhengqu/RoamTV/releases)
[![License](https://img.shields.io/badge/license-GPLv3-4FD1C5?labelColor=0B1420)](LICENSE)

## 遥控器就是界面

![RoamTV 中文首页：左侧导航、节点列表、右侧操作栏和底部按键提示](docs/assets/ui/zh/home.png)

每个任务一个页面，采用贴近屏幕边缘的固定安全边距，焦点环和底部按键提示始终可见。方向键移动焦点，OK 选择，返回上一级，菜单键（或页面上的“更多”按钮）打开当前项的操作；首页还可以用播放/暂停键快速连接或断开。

选中节点后，操作栏集中连接、测试、编辑、二维码、更新订阅和删除。设置页支持莫奈动态色彩（Android 12+，只改变配色）。

## 三步开始

![三步开始：导入节点或订阅、选择节点、连接](docs/assets/readme/flow-zh.svg)

先在电视上导入，再选择节点并连接；完整安装步骤见[安装](#安装)。

## 能力

**节点与订阅**：手动节点和分组；订阅更新、重命名和删除；搜索、排序、延时测试和实时代理速度；xdrive 传输支持服务、远程目录、密钥和额外 JSON。

**导入**：剪贴板、本地文件、完整 JSON 配置，以及不需要摄像头的手机配对页面（二维码 + 一次性配对码）。

**节点编辑器**：VMess、VLESS、Shadowsocks、SOCKS、HTTP、Trojan、WireGuard、MASQUE (+WARP)、Hysteria2 和自定义配置；也支持自定义 outbound JSON 和完整的自定义客户端配置。Hysteria2 仅保留编辑与导入兼容，实际连接能力见[协议与 ABI](#协议与-abi)。

**路由与 DNS**：域名、IP、端口、进程和入站标签规则；域名策略、DNS 服务器、DNS 路由；分应用代理。

**资源与运维**：`geoip.dat` 和 `geosite.dat` 位于应用私有 `app_assets` 目录，可查看大小和日期，并通过 URL、本地文件或“下载全部”更新；连接日志、级别选择和搜索；通过系统文件选择器备份和恢复配置；更新检查、开源许可和 About（显示内置核心版本）。

**连接模式**：VPN 模式通过 Xray 和 hev-socks5-tunnel 建立系统级 TUN；仅代理模式提供本地 SOCKS/HTTP 代理；Root 模式通过内置 `libhevsockstun.so` 建立 TUN。

## 设置与更多

| 设置 | 更多 |
|---|---|
| ![中文设置页：用户界面设置与开关](docs/assets/ui/zh/settings.png) | ![中文“更多”页：日志、备份、检查更新和关于](docs/assets/ui/zh/more.png) |

## 协议与 ABI

内置 **Xray-core 26.12.31** 支持 VLESS（含 Reality 和 XTLS 流控）、VMess、Shadowsocks、Trojan、WireGuard、MASQUE (+WARP)、xdrive（Google Drive、S3、template、local）、SOCKS/HTTP 出站，以及单条 outbound 注入的自定义 JSON。

Hysteria2 的编辑字段和分享链接解析仍保留，以兼容导入的配置；但内置 Xray 核心没有 Hysteria2 出站，TUIC 也未实现。实际连接请使用上面的协议。

发布 APK 覆盖：

| ABI | 典型设备 |
|---|---|
| `arm64-v8a` | 当前主流 64 位电视和电视盒子（首选） |
| `armeabi-v7a` | 较老的 32 位电视和电视盒子 |
| `x86` / `x86_64` | 模拟器和 Intel 平台盒子 |
| `universal` | 任意设备，体积更大 |

## 安装

适用于 Android 8.0（API 26）及以上的 Android TV、Google TV 和电视盒子。

1. 打开 [Releases](https://github.com/fuzhengqu/RoamTV/releases)，优先下载 `RoamTV_<版本>_arm64-v8a.apk`；只有较老的 32 位设备才用 `armeabi-v7a`。不确定设备架构时下载 `universal` 包。
2. 允许文件管理器或浏览器安装应用，然后在电视上打开 APK。
3. 也可以使用 ADB 侧载：

   ```sh
   adb install -r RoamTV_<版本>_arm64-v8a.apk
   ```

4. 打开 RoamTV，导入节点或订阅，选择节点并连接。首次使用 VPN 模式时，Android 会显示 VPN 授权确认。

每个 APK 都附带 `.sig` 签名文件，发布页还提供 `RoamTV-public-key.asc`。安装非自行编译的版本前，建议先校验签名。

## 手机导入

1. 在电视上打开“导入”，选择手机/配对选项。
2. 电视显示二维码和一次性配对码。
3. 用手机扫描二维码，输入配对码，粘贴配置或订阅地址。
4. 手机用一次性会话密钥和配对码加密后，通过局域网发送给电视；配对会话会在短时间内过期。

电视不打开摄像头，配对不需要账号或云端中转。手机页面由电视提供，不加载第三方脚本。

## 隐私

RoamTV 不包含分析、广告或遥测。节点、设置和日志保存在设备本地；网络请求只发往你配置的服务器、订阅、更新地址和资源地址。具体数据与端点见 [PRIVACY.md](PRIVACY.md)。

## 限制

- 不提供服务器、账号或订阅服务。
- Hysteria2 配置可以保存和编辑，但内置 Xray 核心无法连接；TUIC 未实现。
- 部分流媒体服务会封禁代理/VPN 流量，与客户端无关。
- 界面为电视设计，可在手机和平板上运行，但不是触控优先的手机客户端。
- Root 模式取决于设备的 root 实现，原厂电视通常不可用。
- 真机验证覆盖 Sony BRAVIA 上的 VLESS，以及模拟器上的 UI、导入、路由、备份和设置；其他协议有单元测试覆盖，但发布记录中没有真实服务器验证。

## 开发

- Android 工程位于 `android/`（Kotlin、Gradle Kotlin DSL、Compose for TV）。
- 工具链、原生库构建与发布复现：[docs/COMPLIANCE.md](docs/COMPLIANCE.md)。
- 内置核心版本和更新流程：[docs/NATIVE_CORES.md](docs/NATIVE_CORES.md)。
- 电视布局基线：[docs/UI_BASELINE.md](docs/UI_BASELINE.md)。
- v2rayNG 上游跟进与功能矩阵：[docs/UPSTREAM_V2RAYNG.md](docs/UPSTREAM_V2RAYNG.md)。
- 所有构建工具位于仓库内的 `.tooling/` 目录，不修改系统级环境变量。

## 许可证

RoamTV 是依据 **GNU 通用公共许可证第 3 版** 授权的自由软件。修改声明、上游来源标注、第三方许可文本与对应源码提供方式见 [LICENSE](LICENSE)、[NOTICE](NOTICE) 与 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)。

本项目是独立衍生作品；上游作者与本修改无关，亦未为本修改背书。本项目不提供担保。
