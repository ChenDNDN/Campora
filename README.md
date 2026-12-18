# Campora（校园助手）

<p align="center">
  <strong>面向高校学生的原生 Android 校园服务客户端</strong>
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-299D7C.svg"></a>
  <img alt="Platform: Android 12+" src="https://img.shields.io/badge/Android-12%2B%20(API%2031%2B)-0E4F43.svg">
  <img alt="Kotlin & Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-1C1C1E.svg">
</p>

Campora 是一款基于 **Kotlin + Jetpack Compose + Material 3** 构建的原生 Android 校园客户端，提供 **Classic（经典）** 与 **Liquid Glass（液态玻璃）** 双主题视觉体验、多高校业务解耦架构，以及课程表、教务查询、本地动态提醒、校园服务与安全本机备份等能力。

> **仓库边界说明**：本公开仓库仅包含 **Campora Android 客户端** 源码与客户端侧文档；Campora 云端后端服务与官网源码由独立私有仓库维护。

---

## 核心特性

- **双视觉主题与流畅动效**：内置 Classic 与基于 `third_party/glasmio`（`v0.1.6`）的 Liquid Glass 双主题；支持浅色无边框卡片与深色 OLED 纯黑层级；由全局 `CampusMotionController`（Campus Motion 2.1）驱动镜像转场与不透明预测返回。
- **四独立返回栈导航**：主页、日常、功能、我的四个主标签各自维护独立返回栈，搭配固定顶栏矢量形变与 80% 宽侧推面板。Liquid Glass 标签栏在胶囊内显示经典实心图标，外部保留镂空轮廓。
- **Campora ID 与多端账户体系**：支持邮箱/密码与 QQ 一键登录、双向绑定与安全解绑、设备会话管理及个人资料/头像同步；同时支持本机优先使用与加密本地存储。
- **本地动态提醒**：基于本机课表、考试、待交作业与常用校区班车计划的离线调度提醒，支持 Android 16 实时更新与 vivo / iQOO OriginOS SuperX 适配。
- **实用工具与安全备份**：内置原生相机/相册离线扫码（ZXing-C++，保留 ZXing Java 回退，支持 Micro QR、rMQR、多码与反色）、独立全屏搜索设置页、深浅色应用图标切换，以及严格校验 `cn.campora.app` 身份的本机 JSON 备份导入/导出。

---

## 高校支持矩阵

Campora 通过 `CampusSchools`、`SchoolProviders` 与 `CampusBusinessPolicy` 实现通用能力与学校专属业务解耦：

| 高校 | 标识 | 认证与会话 | 教务与教学云 | 校园服务与离线资料 | 当前状态 |
|---|---|---|---|---|---|
| 未选择学校 | `none` | Campora ID / QQ | — | 通用工具、提醒设置、本机备份 | 已实现 |
| 北京邮电大学（BUPT） | `bupt` | 实验性原生统一认证（CAS + 加密持久化） | 实验性移动教务查询、实验性教学云课程与作业同步 | 校际班车周表与倒计时、离线校区地图、参考通知、受控免密校内网页直达 | 实验性 / 持续真机验证中 |
| 天津科技大学（TUST） | `tust` | 实验性原生 CAS + 二次认证 | 未接入 | 滨海 / 河西校区选择 | 部分实现 |

> 详细接口边界与实验性限制见 [业务接口契约](docs/API.md)、[高校认证说明](docs/SCHOOL_AUTH.md) 与 [已知问题](docs/KNOWN_ISSUES.md)。

---

## 界面预览

> 🚧 真机截图展示区已预留（待补充最新 `1.3.x` Classic / Liquid Glass 深浅色实机截图）。

---

## 项目结构

```text
Campora/
├── app/                     # Android 主应用模块（applicationId: cn.campora.app）
│   └── src/main/
│       ├── kotlin/cn/campora/app/
│       │   ├── design/      # 设计系统、双主题、色板、阴影、顶/底栏与触觉
│       │   ├── motion/      # Campus Motion 2.1 转场、形变、抽屉与动效
│       │   ├── navigation/  # 四主标签与个人/业务导航
│       │   ├── data/        # DataStore、备份编解码、云端 API 与 QQ 账户仓库
│       │   ├── feature/     # home / academic / account / settings / scanner 业务模块
│       │   ├── reminder/    # 本地提醒调度与 OriginOS SuperX 适配
│       │   └── school/      # 多高校抽象与 bupt/、tust/ 专属实现
│       ├── res/             # 按 6+1 职责域组织的资源目录（见 docs/RESOURCES.md）
│       └── assets/          # 离线法务文本、学校参考数据与地图资源
├── macrobenchmark/          # 本地转场与性能基准测试模块
├── third_party/glasmio/     # Liquid Glass 依赖子模块（固定 v0.1.6）
├── scripts/                 # QQ SDK 校验与 SFCompose 资源处理脚本
├── docs/                    # 架构、设计系统、签名、测试与项目状态文档
└── .github/                 # CI 工作流与 PR / Issue 模板
```

---

## 本地构建

请将 Git 加入 PATH。Gradle 在 `.gradle/campora-glasmio/` 内为固定版本的 Glasmio UI 应用[图标补丁](gradle/glasmio-tab-icons.patch)，子模块工作树保持原样。

### 环境要求

- **JDK**：21（Temurin 推荐）
- **Android SDK**：`compileSdk 37.1`、`targetSdk 36`、`minSdk 31`
- **构建工具**：AGP `9.4.1` / Gradle `9.6`（使用仓库自带 `./gradlew`）、Build Tools `36.0.0`、NDK `27.1.12297006`、CMake `3.22.1`
- **其他工具**：Git、Python 3（`python3` 需在 `PATH` 中可用）

### 克隆与编译

```bash
git clone --recursive https://github.com/ChenDNDN/Campora-Android.git
cd Campora-Android

# 如已普通克隆，请先拉取固定版本的 Glasmio 子模块
git submodule update --init --recursive

# 准备第三方依赖与 SFCompose 资源输入
python3 scripts/prepare_qq_sdk.py
python3 scripts/prepare_sfcompose_sources.py

# 运行单元测试、Lint 与 Debug 构建
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

### 正式签名构建

未配置签名环境变量时，`:app:assembleRelease` 仅产出未签名 APK（不可安装）。正式发布 APK 仅在 `main` 分支的受控 CI 环境中通过六项仓库 Secrets 完成 **V2 + V3** 固定签名与指纹校验，详见 [签名与发布指南](docs/SIGNING.md)。

---

## 文档导航

完整文档目录见 [docs/README.md](docs/README.md)，常用入口：

- [开发协作指令（AGENTS.md）](AGENTS.md) — 工程红线、分支/提交规范与版本递增规则
- [架构总览](docs/ARCHITECTURE.md) — 模块边界、核心组件与包结构规划
- [设计系统](docs/DESIGN_SYSTEM.md) / [Liquid Glass](docs/LIQUID_GLASS.md) — 双主题、色彩与动效规范
- [资源目录规范](docs/RESOURCES.md) — `app/src/main/res/` 职责域划分与命名约束
- [身份与数据规则](docs/MIGRATION.md) — 包名一致性与本机备份协议（`schemaVersion = 1`）
- [实时状态](docs/PROJECT_STATE.md) / [更新日志](CHANGELOG.md) / [已知问题](docs/KNOWN_ISSUES.md)

---

## 参与贡献

欢迎通过 Issue 反馈问题或通过 Pull Request 提交改进：

1. 阅读 [AGENTS.md](AGENTS.md) 了解分支、版本与代码约束。
2. 从最新 `main` 切出语义分支：`feat/*`、`fix/*`、`refactor/*`、`docs/*` 或 `chore/*`。
3. 提交信息与 PR 标题遵循 **Conventional Commits**（如 `feat(timetable): 支持自定义周次显示`、`fix(auth): 修复会话失效后未清理状态`）。
4. 涉及 `app/` 的改动请按规范递增 `app/build.gradle.kts` 中的 `versionName` 与 `versionCode`，并确保单元测试与 Lint 通过。

---

## 开源许可与第三方声明

- 本仓库原创客户端代码采用 **[Apache License 2.0](LICENSE)** 协议开源。
- **特别说明**：Campora 品牌图标与视觉标识、各高校校徽/地图等校园资料、以及构建期拉取的第三方商业 SDK（如 QQ Connect SDK 3.5.20）与上游素材，均各自遵循其原有版权与许可条款，不包含在本仓库 Apache-2.0 代码授权范围内。详见 [许可审计记录](docs/LICENSE_AUDIT.md) 与 [docs/licenses/](docs/licenses/)。
