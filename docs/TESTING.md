## 1.3.25 扫码验收

- JVM 的 ScanCodesTest 覆盖配置与码制映射、带行填充的灰度数据、结果去重与 12 条上限、透明底、低对比度和空白图。ReminderPlanTest 保留 Java 解码往返测试。两者均无法证明 JNI 已加载。
- iQOO 13 真机待测。对照 1.3.24 与 1.3.25，固定亮度、距离和光源，每组重复 20 次。用同一批已知内容的 QR、Micro QR、rMQR、Data Matrix、Aztec、PDF417、MicroPDF417、EAN-13 和 Code 128 测相机与相册。记录 3 秒内正确率、误识别数、预览首帧至正确结果的中位耗时与 P95，另记录冷启动耗时。用 Micro QR 或 rMQR 验证原生路径。
- 补测透明 PNG、反色、低光、长截图、小码、旋转、图中多码及无条码纹理。检查中心优先、切换结果、返回重入、连续对焦和反复选图内存。微信菊花码及抖音圆码不应当作可解析的通用二维码。

---

## 1.3.6 验收

- 自动化校验：新增 `AcademicExamsTest` 覆盖常见教务考试日期解析、今天/待考/待公布/已结束排序与筛选逻辑；全量单元测试、`python -m py_compile server/main.py`、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2`（42 文件、0 明文资源名、0 UI `drawable/`）与固定 V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 从 `1.3.5` 覆盖升级至 `1.3.6`，实测经典模式底栏原底部模糊观感、全站小字提示前透明圆圈感叹号对齐效果、设置/学校及子页退出重进置顶、日常频道抽屉禁止下滑与长按拖动松手提交、「个性化」菜单拆分以及重构后的考试页面视觉与学期刷新。

---

## 1.3.5 验收

- 自动化校验：扩展 `CamporaCloudApiTest`（`Campora ID`、邮箱注册/登录解析、邮箱格式校验、冲突与最后一种方式解绑错误映射）与 `PersonalManagementNavigationTest`（「账户与安全」及旧 `"账户"` 栈兼容迁移）；`python -m py_compile server/main.py` 语法通过；全量单元测试、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2`（42 文件、0 明文资源名、0 UI `drawable/`）与固定 V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 实测首次进入账户引导页与右上角跳过、邮箱注册生成 `Campora ID` 与绑定 QQ、QQ 登录绑定邮箱与解绑保护、修改昵称、全站主页/日常/功能/我的/设置/法务页顶部与底部两段式渐进模糊一致性、贴右紧凑 A–Z 首字母选择栏与气泡对齐、长按日常顶栏仅震动 1 次，以及长按拖动排序日常频道。

---

## 1.3.4 验收

- 自动化校验：全量单元测试、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2`（42 文件、0 明文资源名、0 UI `drawable/`）与固定 V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 从 `1.3.3` 覆盖升级至 `1.3.4`，实测设置首页/普通子页/三份法务页顶部模糊与主页面一致性、深浅色设置搜索框与关闭圆钮阴影/描边及收回无放大镜形变，以及紧凑 `40dp` 课程表在单屏下的排版与可读性。

---

## 1.3.3 验收

- 自动化校验：新增 `CamporaCloudApiTest` 覆盖 QQ 云端返回解析、版本号比对与强制更新判定、非 HTTPS 下载链接拦截、全局公告解析与关闭状态；`python -m py_compile server/main.py` 语法通过；全量单测、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2`（42 文件、0 明文资源名）与固定 V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 从 `1.3.2` 覆盖升级至 `1.3.3`，实测 QQ 授权登录后自动同步至 `api.campora.cn`、断网降级与恢复同步、注销云端账户、「关于」页检查更新与跳转 GitHub Release 下载，以及首页公告条展示与关闭。

---

## 1.3.2 验收

- 自动化校验：新增 `DailyChannelPolicyTest` 覆盖 5 频道标准化、去重、顺序持久化编码、增减与「至少保留 1 个频道」兜底边界；全量单测、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2`（42 文件、30 `xml/` 折叠混淆、0 UI `drawable/`）与固定 V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 从 `1.3.1` 覆盖升级至 `1.3.2`，实测学校/认证/教务三页滚动后进入/返回时的校徽无位移表现、课程表不透明盖线与全显课程名地点、新「关于」页排版、深浅色 A–Z 首字母气泡与设置搜索框边缘一致性、「我的」页绿色状态、认证/教务转圈打勾动效、「日常」顶栏左滑渐显箭头与右侧模糊、以及长按顶栏/设置常规管理 5 频道排序与增减。

---

## 1.3.1 验收

- 自动化校验：新增 `BuptUcloudAndSessionTest` 覆盖 `school/bupt/` 与 `school/tust/` 目录分包、`BuptWebSessionBridge` 域名白名单与 Cookie 格式化、`PersistedSsoCookie` 序列化与过期过滤、`BuptUcloudClient` 课程/作业/详情解析与快照生成；更新 `CampusBusinessTest` 覆盖北邮实时作业门禁与 `bupt_web/*` 权限隔离；全量单测、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产与 Release APK `aapt2` / V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 使用真实北邮账号测试统一身份认证（含可选保存统一认证密码）、`CASTGC` 免密打开教学云作业页与官方校园通知、配置 GitHub Actions 教学云 OAuth 变量后的自动同步与 1 小时作业提醒，以及退出认证/切换学校后的彻底清理。

---

## 1.3.0 验收

- 自动化校验：`CampusPaletteTest` 新增 `settingsCapsuleRestoresChatGptSmallAndLargeGeometry()` 校验 `54dp / 70dp / 27dp` 大小胶囊规范；全量单测、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验与 Release APK `aapt2`（42 文件、30 `xml/` 折叠混淆、0 UI `drawable/`）及固定 V2+V3 签名校验通过。
- 真机待验（未测试）：iQOO 13 从 `1.2.36` 覆盖升级至 `1.3.0`，逐页验收设置/我的 `27dp` 大小胶囊与 `18dp` 分组间距、「应用图标」单层并排卡、功能/成绩/考试/作业/空教室/班车/通知 `24dp` 卡片体系、课程表周次胶囊工具栏与 `10dp` 色条课程块、全站纯白/OLED 顶栏圆钮、首页上课实时进度条与校园服务图标底托、课程详情自适应底部面板及教务保存密码自定义弹窗。

---

## 1.2.36 验收

- 自动化校验：`AppIconTest` 验证 7 域 `res/` 全部注册（含 `src/main/res/ui`）、禁止 `res/ui/drawable/`、`res/ui/xml/ui_ic_*.xml` 精确 30 个且全部为 `<glyph>` 根节点（非 `<vector>`）；`CampusPaletteTest` 验证浅色 `#F2F2F7` / `#E5E5EC`、深色纯黑 `#000000` / `#1C1C1E` / `#1E1E21`、表面亮度顺序、WCAG AA 对比度及 `theme_colors.xml` 30 项令牌 1:1 一致；全量单测、阻塞式 `lintDebug` 与 Release APK `aapt2` 审计确认 42 文件（30 `xml/` + 12 系统文件，0 UI `drawable/`、0 明文资源名）。
- 真机待验（未测试）：iQOO 13 覆盖安装 `1.2.36`，逐项检查纯黑 OLED 深色与无边框纯白卡浅色观感、经典底栏轻量化选中胶囊、「学校」↔「统一身份认证」校徽校名静止转场、三份法务页原生排版与顶部渐进模糊、以及重设计后的账户页与 QQ 登录主按钮表现。

---

## 1.2.35 验收

- 自动化校验：`AppIconTest` 验证源码 7 域归档且 `res/ui` 未注册进 `res.directories`；`CampusMotionTest` 验证 50/50 对称淡入淡出、按钮/手势同源曲线与扫一扫 320ms 淡出；`CampusPaletteTest` 验证浅色 `#EFEFF4` 与 `theme_colors.xml` 1:1 一致；Release APK `aapt2` 实测维持 12 文件与 0 明文资源名。
- 真机待验（未测试）：iQOO 13 覆盖安装 `1.2.35`，对比按钮返回与边缘手势返回（含扫一扫）、经典底栏切换即时高亮、浅色模式灰底白卡对比度，以及「学校」页与「关于」页最终排版。

---

## 1.2.34 验收

- 自动化校验：`AppIconTest` 验证 `src/main/res/` 仅含 6 个系统域（禁止 `ui` 域）、`src/main/icons/ui/` 含全部 30 个有效 `<vector>` XML 且 `CamporaUiVectors` 可直接实例化；`aapt2 dump resources` 实测 Release APK `res/` 精确缩减至 12 个文件（0 个 UI 控件 XML）。
- 真机待验（未测试）：iQOO 13 覆盖安装 `1.2.34`，核对设置页、底栏、首页与扫码器全部 30 个编译期生成的矢量图标渲染无误。

---

## 1.2.33 验收

- 自动化校验：`CampusPaletteTest` 覆盖 1.2.33 深浅色阶、亮度单调顺序、WCAG AA 对比度、`glassDiffusion = 0.18f` 及 `theme_colors.xml` 30 项令牌 1:1 一致；全量单测、阻塞式 `lintDebug` 与 Release 固定签名构建通过。
- 真机待验（未测试）：iQOO 13 从 1.2.32 覆盖升级至 1.2.33，在浅色与深色模式下分别检查首页/设置页卡片层次、OLED 碳黑观感，以及 Liquid Glass 悬浮岛（24dp 边距 / 0.18f 扩散 / 蓝色选中透镜）在密集课表滚动时的清晰度与通透度。

---

## 1.2.32 验收

- 自动化校验：`AppIconTest`（7 域目录/前缀、30 个 `ui_ic_*.xml`、`brand_paths.xml` 单一真源、`ic_stat_campora.xml` 居中平移对称、`assets/school/bupt/`）、`CampusPaletteTest`（`theme_colors.xml` 与 `CampusPalette` 1:1 一致）、`DailyServicesTest`、阻塞式 `lintDebug`、Release APK `aapt2 dump resources` 确认第三方冗余贴纸与无用资源已剔除。
- 真机待验（未测试）：iQOO 13 从 1.2.31 直接覆盖升级至 1.2.32，核对状态栏/通知中心小图标、设置页与底栏全部 30 个矢量图标、高清校区地图缩放、扫码器、QQ 登录与 Liquid Glass / 经典双模式表现。

---

## 1.2.31 验收

核对应用源码、测试及子模块引用与 1.2.29 一致。真机从 1.2.30 覆盖安装，检查深浅色、选中透镜、滑动回弹和经典模式。

---

## 1.2.29 验收

检查共享扩散量为 0、背景采样开启。分别在深浅色下滚动彩色图片和密集文字，确认选中区压暗、蓝色标签、横拖和松手回弹，胶囊外没有额外模糊。回归经典模式。

---

## 1.2.28 验收

- 让彩色内容和密集文字滚过底部，确认胶囊外无模糊带或渐隐遮罩，检查 Android 12 兼容路径。
- 浅色未选项黑色，深色未选项白色，选中图标及文字均为蓝色。背景滚动不切换配色，应用外观变化时同步更新。
- 实测横拖与松手、重选日常、横屏避让和扫码返回。检查经典底栏、日常顶部及其他按钮保持原色。

---

## 1.2.27 验收

- 自动化覆盖旧值开、关、新安装、两种标签栏偏好保留与中性色连续变化。
- 1.2.26 打开“减少透明度”后覆盖安装。检查常规设置、搜索、冷启动、触觉偏好和标签栏样式。
- 让课表与文字从胶囊下方滚过。检查背景明暗反转时前景能跟随，无明显接缝或重复影像。API 31–32 检查渐隐过渡，33+ 检查渐进模糊与折射。
- 检查横屏避让、连续横拖、取消、重选日常、扫码进退、系统动画关闭与经典模式回归。记录真机帧时间。

---

## 1.2.26 中性极简配色与 Liquid Glass 验收

- 自动化：CampusPaletteTest 检查黑白灰语义色、深浅色层级与选中内容中性状态；运行单测、阻断式 Lint、Debug 构建、SFCompose 资源与许可证检查。
- 主题：浅色检查白色背景 / 浅灰表面 / 黑色主要操作；深色检查石墨灰层级 / 白色主要操作；Material 3 primary / secondary / tertiary 不出现翡翠品牌色或北邮蓝。
- 交互：检查导航选中、开关、学校认证与主要确认按钮均为黑白灰；原始品牌图标、校徽和第三方服务品牌色保持不变。
- Liquid Glass：确认 GlassAppearance 使用默认 Regular diffusion（0.5）及 adaptiveColorScheme；玻璃与选中内容均不带翡翠色滤镜；保留 Glasmio 原生 Control Lens、折射、按压抬升和弹簧。
- 设置：切换「减少透明度」后即时生效，重启后保持；Classic 模式不受影响；默认关闭。
- 减少动态效果：确认 Glasmio motion clock 遵循 Android / Compose 系统动画缩放设置。
- 真机：iQOO 13 / OriginOS 检查深浅色、纯色与照片/动态内容背景、镜片拖动/按压、快速切换、系统导航区域、设置重启与无障碍减少透明度。CI 不替代真机验收；帧率与像素级一致性未经测量不得宣称。

---

# 测试与自动化验证总览（Campora 1.2.24）

## 自动化 CI 门禁（`.github/workflows/build-apk.yml`）
- 校验 `third_party/glasmio` 固定子模块提交与官方 QQ SDK 3.5.20 SHA-256。
- 执行单元测试（含 `AppIconTest` 6 域资源结构、命名前缀、色值令牌、`ic_stat_campora` 1:1 比例与中心对称断言）、阻断式 Lint、Debug 构建与运行时许可证扫描：
  `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:scanRuntimeLicenses`
- 校验 SFCompose 按需打包资产（`scripts/verify_sfcompose_assets.py`）。
- PR 仅执行上述 Debug 与门禁校验（修改 `app/` 时强制检查 `versionCode +1` 与 `versionName` 递增）；`main` 发布分支额外构建 Release APK，显式执行 V2 + V3（关闭 V1/V4）`apksigner` 签名与 API 24+/平台双范围校验，核验 `cn.campora.app`、证书 SHA-256 与 QQ MD5、ZIP 完整性并上传产物。
- 可选本地性能测试：`gradlew.bat -PcampusBenchmark=true :macrobenchmark:connectedBenchmarkAndroidTest`（需真机，不纳入常规 CI）。

## 1.2.24 验收重点
- 自动验证：`AppIconTest` 校验 6 域 `res/` 结构与前缀、`<application>` 与 `.LauncherDark` 1:1 共用 `@mipmap/ic_launcher`、`ic_stat_campora.xml`（`768×768`、`+128` 平移、180° 中心对称）及 `ReminderEngine` 接线。
- 真机验收（待测）：从 1.2.23 覆盖升级安装 1.2.24，核对原生状态栏小图标、通知中心图标、桌面图标与文件管理器 APK 图标四处标志占比一致性，并核对关于页、设置图标预览与菜单品牌标志无回归。

---

# 1.2.23 通知图标验收

AppIconTest 对照两种原图和单色图的路径、固有尺寸与画布，分别验证桌面别名、应用级图标和 SuperX 引用。真机在保留数据的前提下从 1.2.22 升级，复查状态栏及展开的通知，区分系统外框与内部标志。仅检查图标，避免保存通知正文。

# 1.2.22 应用图标验收

运行 AppIconTest 检查画布、矢量轮廓、自适应图层留白和圆形入口。实机从 1.2.21 覆盖升级后，核对 APK、深浅色桌面、系统主题图标、设置预览、关于页、菜单和新发测试通知。区分标志占比与系统外框大小，iQOO 13 另验课程原子通知。

# 1.2.21 通知图标尺寸验收

同一台设备、相同显示缩放下发送测试通知。对比 1.2.20 及 1.2.21 通知左侧彩色标志、状态栏和标题单色轮廓，分开记录标志与系统外框宽度。核对深浅色桌面入口不变，检查系统应用信息图标。

# 1.2.20 通知图标验收

AppIconTest 比对标准通知的透明底标志路径和两种桌面图标映射。在「设置 → 通知」开启通知后发送测试通知，核对状态栏和展开后的通知图标。切换应用图标后退到桌面，检查下一条 SuperX 课程通知。不支持时检查普通通知。覆盖升级时核对仍在栏的有效提醒更新、已划掉的提醒不重新出现。

# 1.2.15 验收

CampusMotionTest 按 0–100% 每 1% 检查普通页、设置内页及跨层正反向透明度、位移、内容互斥，手势与按钮视觉函数一致；对规范时间曲线验证 f(t)+g(1-t)=1，并验证实际视觉采样逆向。扫码从首页/设置底页进入、退出和预测返回均为零位移，底页不透明，仅扫码层透明度变化。保留菜单动作等待真实收回与单次触发测试。真机需录屏比较完整进退（含顶部与底部）、手势取消与中断、扫码相机启动/退出、双主题深浅色及覆盖安装，单测不能替代真机视觉验收。

# 1.2.14 验收

CampusMotionTest 对 0–100% 每 1% 检查前后内容透明度乘积为 0，覆盖普通推入/退出、设置和扫码覆盖层；验证 5% 位移、42% 交接、预测返回双层不透明、实际屏宽位移、扫码无普通滑动；验证菜单动作必须真实关闭后执行、重复点击拒绝、取消旧访问动作、新访问闭合。ReminderPlanTest 更新位移期望。设备需分别验证经典/Liquid Glass、深浅色，首页卡片→设置/扫一扫→返回及设置卡片→使用条款/隐私政策/开源许可→返回、外部链接返回、快速重复点击与返回键。慢放录屏检查完整收回后导航、无旧卡片复播与无文字叠影。预测返回完成/取消、相机、IME、滚动位置与固定顶栏检查。单测不能证明视觉流畅度，真机尚未验证。

# 1.2.13 Campus Motion 验收

CampusMotionTest 验证位移、刚度、阻尼、完整手势进度边界、真实上一目的页映射、双层推入/退出逆向一致性、下层不透明、各标签栈独立及回退；原位移回归同步更新。真机重复首页快捷卡片→设置/扫一扫→返回至少 20 次，逐帧确认不出现旧卡片；主页/详情/设置子页快速往返、从左右边缘拖动并取消/完成返回手势、上一页真实内容和滚动位置、顶栏形变与底栏显隐跟手、快速反向及第三目标排队、深浅色及双主题检查。特别检查登录草稿、切学校时栈与业务隔离、课程面板/键盘优先返回、扫码权限和系统栏恢复。无全屏空白、固定槽位零位移为验收目标而非已测结论。

- debug APK：`adb logcat -s CampusMotion` 查看每 120 帧的本地 JankStats 聚合。
- 可选 Macrobenchmark：在准备好 QQ SDK 与 SFCompose 资产的工程中执行 `gradlew.bat -PcampusBenchmark=true :macrobenchmark:connectedBenchmarkAndroidTest`；独立 `cn.campora.app.benchmark` 测试包，使用真机，输出 FrameTimingMetric 和 Perfetto traces（Android Studio / ui.perfetto.dev）。不要将测试包作为正式版本交付。正常 CI 不包含可选模块；模块与设备尚未实际运行。测量需区分 60/120Hz、p50/p95/p99 与 frame overrun，不能把 debug 聚合当作正式性能结论。

# 1.2.12 验收

CampusFixedHeaderTest 覆盖目标槽位映射、同拓扑曲线及反向端点。真机需逐帧检查主页至详情、详情至详情、主页至设置、设置根/子页、认证页、扫码往返；同槽位无位移/重复外壳，缺失槽位仅淡出且无误触，新槽位淡入；快速返回、菜单、键盘、侧推、Glasmio、深浅色和覆盖升级回归。未实测不得声称通过。

# 1.2.11 验收

CampusMorphTest 检查固定配对拓扑、端点、中点及进度钳制；CampusPaletteTest 检查底栏 accent 隔离。真机检查连续反转、侧栏拖拽中止、快捷菜单、设置搜索 X 与系统 IME 返回、选项菜单及双主题深浅色，确认触控区域、Glasmio 和减少动画设置不受影响；120Hz 帧率未实测。

# 1.2.10 验收

新增石墨灰色板和深浅色侧栏遮罩回归测试。真机需对比经典和 Liquid Glass 的深浅色组合、首页/设置/课表/课程详情/菜单、启动及系统外观切换、顶部底部渐变、法律文档、扫码相机与覆盖升级。检查实际色值、文字辨识度、玻璃采样及是否闪黑。未实测不得声称通过。

# 1.2.9 验收

CourseSheetTest 覆盖周次间隔、缺失字段、单节与连堂、功能标签路由。设备检查 1.2.8 覆盖升级、深浅色面板高度、长文本滚动、关闭后课表位置、通知和首页入口、设置顺序及功能页标题。

# 1.2.8 验收

PageMotion 正反向位移测试覆盖 1080px、1440px 和取整。检查设置进退、普通页面进退及主标签无转场。安装时从 1.2.7 覆盖升级。浅色和深色分别检查通知页开关、分组、提前时间菜单和系统设置入口。

# 1.2.7 验收

- ReminderPlanTest 覆盖 1080px 对应 918px、课前与上课、短长课间、重新同步、结束撤回、跨夜、缺失时间、已交作业、二维码与六种其他码制的编解码、低对比度反色与双码。
- 设备检查从 1.2.6 保留数据升级，通知默认关闭。允许后验证课中单卡与点击详情、关闭清理、系统拒绝后关闭开关。离线课表另需授权。检查切学校、退出认证、退出备份后清除旧计划。
- 快速切主标签，窄屏将日常栏滑至末端再回到最左。分别检查实拍和相册多码。iQOO 13 另测原子通知、熄屏调度与普通通知回退。自动测试不能证明真机时序。

# 1.2.6 验收

- 放慢动画切换四个主标签，检查按钮不移动、不消失。进入详情后顶栏随页面滑动。对照浅色、深色、扫码返回的静止及按下边缘。
- 用测试备份检查 14 节、起止时间、当天指针、课间和周末，切周、日视图、课程详情、重叠课程及其他周无指针。
- 对照 2026 年 8 月 19 日后勤部四张表，检查 9 月 7 日起与 8 月 27 日至 9 月 4 日两组，均先西土城路后沙河。大字模式左右滑动时首列保留。
- 选择学校、认证错误码索引长按并滑动 A、B、T、Z，气泡尖端跟随字母，无对应项时不误跳，释放即消失。

# 1.2.5 扫码回归

验证 30 fps 与 8 fps、重复时间戳、长停顿、暂停后恢复以及无时间戳纹理。用 1.2.4 模拟器原环境覆盖安装，确认预览画面持续变化，返回后摄像头释放，反复进入可再次显示。模拟器耗时不作为真机数据。

# 1.2.4 验收

- 在经典、Liquid Glass 和深浅两种外观中切换底栏、进入详情、详情再进入详情、设置进出和快速返回。观察旧内容连同顶栏向左退出，新内容随后从右进入，返回方向相反。扫一扫仍为独立淡入。返回日常页时保留选中项，滚动中的内容可穿过顶部模糊。
- 窄屏及大字体检查日常标签的首尾渐变，选中项不被遮挡。周视图只在当天列显示红线，日视图切到非今天、非本周或超出显示时段时不出现红线。检查短课、重叠课程与周末。
- 首页保留下一节课摘要，移除今日课程列表。点击加号，核对菜单和设置页菜单都在按钮下方 4 dp。检查减号、卡片外部、系统返回均能收起。
- 班车对照[后勤部通知](https://hq.bupt.edu.cn/info/1010/1541.htm)第二时段两张表，切换出发校区和周一到周日。周五西土城路 12:00 三辆，周末仅西土城路 08:30、沙河 17:30。
- 两校区地图缩略图可随列表滑动且不响应缩放。点开后双击、捏合、拖到边界、旋转、重置、点黑边关闭及系统返回。核对楼名细节、反复开关内存占用与加载失败提示。
- iQOO 13 分别冷启动、热启动、从后台恢复扫码并测试弱光、早到结果、拒绝授权和图库识别。记录点击到首个稳定可见帧耗时及预览卡顿，未测量前不作性能结论。

# 1.2.3 acceptance

- Classic bottom solid row and system inset consume background touch; visible content within the gradual blur above the bar remains clickable and scrollable. Top guard matches the fully opaque stop; actual header controls take precedence. Check both themes, keyboard and system insets.
- On Daily, scroll vertically through each page: content must move behind the top header blur, with no opaque blank strip or clipped list at the header. Header labels retain their independent edge blur and horizontal scroll. Text center aligns with both floating buttons, not text-plus-underline; gap is one-quarter font size, underline 85% width. Check enlarged font, narrow width, page switches and detail return.
- Shared main right button is plus; card contains only Scan and Settings. Other business entrances remain intact. Confirm both menu actions and outside dismissal.
- 1.2.2 CI #117 passed; 1.2.3 CI/device checks pending.

# 1.2.2 navigation acceptance

- Drawer: compare light/dark at full 80% open; scrim now 20% black; swipe-close and tap-scrim unchanged.
- Classic: tap the gap above bar and the whole 124dp+system inset blurred region over actionable content; no underlying page click. Verify keyboard shown/hidden and top blur. Tap each 62dp slot outside the 48dp visible pill; correct tab only, no overlap/duplicate feedback. Test with narrow screen and both appearance modes.
- Daily: the text strip must be between the two top floating buttons, without a duplicate strip below; independently scroll the center viewport and verify both buttons remain reachable. Both nav styles label the second tab 日常. Enter/reselect shows 课程表; click/swipe through five tabs in exact order, no main tab changes. Keep timetable's own horizontal scrolling and nested gestures. At larger fonts or narrow width, scroll header independently and verify edge fades/blur; active underline is 85% of measured text width, with 8sp-equivalent separation. Return from a course detail to the same daily subpage. No school/identity permission bypass, no fabricated data; assignment remains old archive only.
- Home shortcuts, More, course details, and categories open full-screen with no main nav; visible/system back restores actual opener and its scroll. From Home “查看课表” opens standalone timetable, not the daily root; “全部服务” opens standalone service page. Management and external browser still follow existing rules. Check both styles, interrupted transitions, system back gesture and process restoration.
- 1.2.1 signed CI success #114; 1.2.2 unit/Lint/build/device results pending.

# 1.2.1 about and legal acceptance

- Push drawer: centered static copy is legible in light/dark and large font, panel remains 80% width with no new clickable controls; existing swipe-close, tap-scrim and Back behavior retained.
- About menu and detail both show Version + actual BuildConfig version. Detail has no panel, center brand glyph/name/version and revised description; check font scaling and dark/light.
- Terms/privacy/licenses load locally in both themes, show the actual installed version, retain full original license and attribution blocks; external HTTPS links are opened by the existing browser handler. No new permissions, dependencies or remote content.
- 1.2.0 CI #113 successful; 1.2.1 build and device checks pending.

# 1.2.0 architecture foundation acceptance

- Verify cold launch while preferences and identity restore; no old-school data before readiness. Select each school, with and without QQ; QQ does not unlock school services. BUPT public services remain usable before authentication, academic routes show the correct authentication/connection action, TUST and guest never open BUPT business pages or URLs.
- Verify Home G adapts to guest, selected, recorded identity and connected states; all More entries are filtered by actual school capabilities; restored inaccessible routes show a gate. Real school API behavior still requires account/device testing.
- Import legacy backup; normal pages must not auto-display it. Explicitly confirm ownership via More, ensure archive badge and independent offline results, no online refresh action on archive pages. Exit view, switch school/identity, reimport or restart: grant expires; original backup remains intact.
- First authentication must preserve its real caller. Switching accounts/schools resets old business detail stacks; deselect after confirmation returns Home, including from authentication. Declining confirmation does not change school. Verify both themes and actual back gestures.
- Existing automatic sync, signing, permissions and legal pages retained. Run unit tests, lint, signed release, and device acceptance before release.

# 1.2.0 school deselection acceptance

- Select a supported school, open switch school from overview or auth, select "未选择", confirm any required logout prompt. After successful preference write, close management and show Home root, without reopening the picker. All four tab stacks reset to their roots. QQ account and imported backups are unchanged.
- Cancelling the confirmation or a failed persistence operation must not navigate Home. Ordinary supported-school changes preserve the original management page.
- Verify on device after the 1.2.0 build.

# 1.1.10 acceptance

- Home G: verify real date/week, missing data, before/during/after class, tomorrow, term boundary, assignment counts and unknown exam dates. Confirm services and all cards return to their actual opener. Check 360dp width, large fonts, dark/light and both tab styles; no invented data.
- School overview: Chinese-only header, equal visible crest diameters, no capsule, campus directly above switch. Index bubble follows touch on school/error index and clears on release. Back returns to the real caller; selection and cancellation preserve appropriate origin.
- Deleted task/material/study-plan routes must not appear in My, More, categories or shortcuts; imported data stays intact. Device and CI results are not presumed.

# 1.1.9 personal center acceptance

- My tab: no title, no account-row surface or arrow, no visual press layer; tap the avatar or text to open account, with the existing haptic setting respected. Long names, large system font, small display width, and a missing avatar should remain usable.
- School group: true selected school/campus, explicit identity status, BUPT-only academic connection row. Unselected school exposes only the chooser. School settings are no longer discoverable from Settings/search. Back from school root or account returns to My; auth/academic first return to the school root. School switch from auth preserves auth destination; cancelling school selection does not expose a false identity.
- Confirm aligned glyphs/labels/dividers, stable rounded group contours and full-row press coverage in light/dark and both navigation styles. Real device acceptance is not yet marked passed.

# 1.1.7 current drawer/navigation acceptance (supersedes earlier drawer notes)

- Closed: horizontal swipe on any page, including timetable, does not open the drawer. Tap the upper-left menu button to open.
- Open: empty panel occupies 80% of the window, the original full-size page translates right and the visible 20% is gray-dimmed; it is not rescaled. Left swipe closes; tap the dimmed page or system Back closes without activating a page item. Blank panel taps do not open anything. Confirm continuous motion and no underlying scroll.
- Confirm four independent tab roots in both classic and Liquid Glass modes, including return to the My tab after using its shortcuts. Verify actual QQ profile and selected-school data, no simulated identity.
- Check entire trigger press overlay plus first/middle/last popup choice rows (including rounded top/bottom edges), in light and dark mode. No dead stripes.
- Device checks are not marked passed until performed. Older notes below document historical versions.

# 早期历史测试记录（1.0.0 – 1.0.3，已被上方 1.2.23 总览取代）

## 历史记录（1.0.0）
- 历史 Debug 构建：https://github.com/ChenDNDN/campora/actions/runs/48246103170（早期 Lint 失败已于后续版本修复并恢复为阻断式门禁）。

## 2026-12-09 界面回归检查（待真机）
- PR #2 单元测试、Lint、Debug APK 及签名和包版本验证已通过：https://github.com/ChenDNDN/campus-assistant/actions/runs/48252565696
- 新任务真机验收：浅色底栏实色及顶缘渐变；部分侧滑后纵向手势不影响主页；底部按钮随进度显示且固定于两侧；半开和全开无白色分界线；设置搜索通过系统返回、失焦或关闭键退出后 X 消失。深色和低 API 回退同时检查。未测试不标为通过。

## 1.0.1 发布验收（待验证）
- PR #3 已通过 CI 48254911533；本次需验证版本门禁、固定签名发布、证书 SHA-256、包名与版本。
- 真机测试同签名低版本到高版本的覆盖安装与数据保留；缺少固定密钥不得以 Debug APK 替代。

## 1.0.2 回归（待验证）
- DrawerGestureTest：阈值、纵向优先、打开关闭、边界拒绝。
- 真机：先纵后横不打开侧栏；半开/全开均不滚动主页；侧栏自身可纵向滚动；点击按钮外关闭、按钮内导航；系统返回优先关闭侧栏；设置淡入、返回保留侧栏；顶栏按钮不透明且模糊保留。
- 固定签名验证及覆盖安装不能用 PR Debug 编译代替。

## 1.0.3 真机验收（待测）
- 各当前路由打开侧栏均无选中底色；底栏主体纯色，渐变与真实模糊无硬边界。
- 设置搜索关闭：系统返回、X、失焦及 IME 收起，搜索宽度与 X 同步恢复。
- 设置首页及所有内部子页从右侧渐入，返回反向，常规→外观/校区→返回常规；验证快速连续点击及深浅主题。
