# 1.3.30 / 124（欢迎页转场统一与对勾停留修复、下载顶栏与文件名解码修复、云平台与校园通知网页修复）

- **欢迎页、登录流程转场与提示条（`MainActivity.kt` / `AuthStepMotion.kt` / `CampusAccountOnboarding.kt`）**：
  - 修复 `MainActivity` 在 `qqState.profile` 到达首帧就提前调用 `markAccountOnboardingSeen()` 打断成功动画的竞态；总停留时间调整为 `700ms`（完整 `360ms` 圆环→对勾绘制 + 约 `340ms` 停留）；
  - 将欢迎页统一视为 A 类主页面：`欢迎页 ↔ 主页` 改为类比扫一扫的 `320ms FastOutSlowInEasing` 原地淡出盖层（底层主页保持不透明无闪烁，顶栏 `≡` / `+` 随 `1 - p` 柔和淡入，消除首帧硬弹）；`欢迎页 ↔ 表单页` 与 `欢迎页内表单页 → 主页` 统一走 `PageMotion.scalar()` + `5%` 横向位移 + `50/50` 淡入淡出交接；
  - `AuthStepMotionLayers` 外层容器始终保持不透明 `.background(bg)`（修复 `p = 0.50` 时漏出主页）；移除取消时误执行的 `finally` 状态清空，确保中途反向切换平滑接续；`showOnboarding` 期间固定 `headerMorphBack = 1f`，左上角圆钮以纯 `←` 淡入，退出表单页至主页时才做 `← → ≡` 形变；
  - 将登录 / 注册表单 4 个步骤内联的 `AuthStatusHint` 改为 `.imePadding()` 底部悬浮圆角提示条（非错误提示 `3.2s` 自动收起，支持点击关闭），弹出与消失时整页完全静止。
- **应用内下载顶栏固定与文件名解码（`CampusDownloadsPage.kt` / `MainActivity.kt` / `CampusDownloadsRepository.kt` / `CampusDownloadsTest.kt`）**：
  - 将根层 `CampusFixedHeader` 抬升至 `downloadsActive` 之上并合并 `downloadsAnim.value`，使左上角单一 `48dp` 圆钮固定原地做 `≡ ↔ ←` 平滑形变；新增非滑动的 `CampusDownloadsTopRightOverflow`，右上角 `⋮` 溢出菜单独立固定原地淡入淡出；
  - 增强 `Content-Disposition` 文件名解码：支持普通 `filename="..."` 里的百分号编码、带语言标签与字符集的 `filename*=`、RFC 2047、`ISO-8859-1`→`UTF-8` 乱码恢复及保留 `+` 号；服务端返回含 `` / `???` 的破损文件名时优先保留正常的 `fallbackName`；补充 4 组回归测试用例。
- **云平台与校园通知内置网页（`Data.kt` / `BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt`）**：
  - 暴露 `currentTeachingSession()` 并在打开 `ucloud.bupt.edu.cn` 时将 `iClass-token` / `iClass-uuid` / `saber-access-token` 注入 Cookie 与 `localStorage`（Cookie 编码空格替换 `+` 为 `%20`，回调使用 `rememberUpdatedState` 防止读到旧会话）；
  - 为无会话的教学云与带 CAS Cookie 的校园通知（`mymob.bupt.edu.cn`）补充 `auth.bupt.edu.cn` SSO 入口封装（`casWrappedUrl`）；
  - 增加主帧 `onReceivedError`、`onReceivedSslError` 与 `onRenderProcessGone` 错误页面及「重新加载」操作。
- **验证**：
  - 本地通过 `:app:testDebugUnitTest`（47 suites / 182 tests / 0 failures / 0 errors / 0 skipped）、`:app:lintDebug` 与 `:app:assembleDebug`；
  - iQOO 13 真机验证（转场手感、对勾时长、悬浮提示、下载顶栏与重下中文文件名、`ucloud` / `mymob` 网页打开）— **未验证**。

---

# 1.3.29 / 123（应用内文件下载、欢迎页与认证动画优化、冷启动防闪屏及内置网页适配）

- **应用内文件下载（`CampusDownloadsRepository.kt` / `CampusDownloadsPage.kt` / `CampusFixedHeader.kt` / `BuptWebViewerPage.kt` / `AcademicAssignmentsPage.kt` / `MainActivity.kt`）**：
  - 通过 `MediaStore.Downloads`（`IS_PENDING` 原子写入）直接将文件保存至系统公共目录 `Download/Campora/`，在 `minSdk 31` 下无需额外存储权限；支持 RFC 5987 UTF-8 文件名解析、常见 MIME 回退扩展名、512 MB 单文件上限、取消、重试、删除、清空记录（二次确认）、系统应用打开 / 分享，索引不落盘 Cookie，退出登录不会自动删除已下载文件；
  - 右上角 `+` 快捷卡片在「扫一扫」与「设置」之间新增「下载内容」入口；全屏「下载内容」页复用渐进模糊顶栏、`48dp` 固定返回圆钮、溢出菜单、进度条与页内底部 Snackbar 提示；
  - 接入内置网页 `setDownloadListener`（透传 `CookieManager` Cookie、`Referer`、`User-Agent` 等）与作业附件直下，下载开始 / 完成在外部页面展示「查看」Snackbar 跳转入口。
- **欢迎页、认证按钮动画与顶栏一致性（`AuthStepMotion.kt` / `WelcomeAnimatedScreen.kt` / `CampusAccountOnboarding.kt` / `AuthFormComponents.kt` / `CampusComponents.kt` / `SchoolLoginPanel.kt` / `MobileAcademicPage.kt` / `MainActivity.kt`）**：
  - 保持欢迎页在同一 Compose 分组并提升 `WelcomeTypewriterState`，从欢迎页切至邮箱页时不重置打字进度，返回后从原字符与阶段继续；
  - 统一 `CampusSpinnerToCheck` 单画布状态动画（`LOADING` / `SUCCESS` / `FAILURE`）：认证/连接中仅显示居中 `24dp` 圆环，成功无缝形变为圆圈对勾并触发一次触觉反馈（`580ms` 停留），失败形变为叉号并做 `260ms` 阻尼水平抖动（`950ms` 停留后恢复，取消 QQ 授权平静恢复不抖动）；覆盖统一身份认证、移动教务连接、QQ 登录、注册账户与邮箱登录按钮；
  - 将根层 `CampusFixedHeader` 抬升至登录引导层之上，使表单页退出返回主页时保持单一固定 `48dp` 圆钮并连续形变 `← → ≡`，消除双圆钮阴影重影。
- **冷启动防闪屏（`CampusBackupRepository.kt` / `Data.kt` / `MainActivity.kt`）**：
  - 使用同步 `SharedPreferences("campora_launch_flags")`（`commit()`）与 DataStore 及 `rememberSaveable` 锁存协同记录 `account_onboarding_seen`，首帧即知晓引导状态，消除重启 App 闪现数帧欢迎页的问题。
- **内置网页桌面端缩放与校园通知地址（`BuptWebViewerPage.kt` / `BuptWebSessionBridge.kt` / `CampusHubPages.kt`）**：
  - 新增 `fitDesktopViewportIfNeeded` 在页面加载完成后（含 `650ms` SPA 复检）对横向溢出的桌面版网页自动按屏宽等比缩放并保留双指缩放，不影响移动版网页与 `auth.bupt.edu.cn`；
  - 将北邮官方校园通知地址更新为 `https://mymob.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154`。
- **测试与验证**：
  - 新增 `CampusDownloadsTest` 并更新 `BuptUcloudAndSessionTest`；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（47 suites / 182 tests / 0 failures / 0 errors / 0 skipped）、`:app:lintDebug` 与 `:app:assembleDebug`；
  - iQOO 13 真机下载、通知栏/文件管理器可见性、带鉴权附件、冷启动防闪屏与覆盖安装尚未实测（未验证）。

---

# 1.3.28 / 122（欢迎页竖线光标与打字震动、公告视觉样式恢复）

- **欢迎页（`WelcomeAnimatedScreen.kt`）**：
  - 恢复逐字打字触觉反馈（`rememberCampusTickFeedback()`），同时保留后台暂停与系统关闭动画时不播动画/不震动的保护；
  - 将跳动圆点替换为拟真输入框竖线光标（`2.5dp × 28dp` 圆角细竖线，打字/删字过程中常亮，停顿等待时按 `530ms` 节拍利落亮灭闪烁，空行贴齐起始位置，后台暂停与关闭动画时常亮）。
- **首页公告（`HomeNotices.kt`）**：
  - 恢复 `1.3.26` 公告视觉样式：置顶公告恢复 `24dp` 圆角、语义柔光渐变、`0.75dp` 语义细边、浅色 `campusShadow`、图钉眉标胶囊与日期、4 行正文与语义色「展开全文」；普通公告恢复 `22dp` 圆角 `Surface`、浅色 `campusShadow`、`7dp` 语义圆点、`26dp` 关闭圆钮、3 行正文与 `scaleOut(0.97f)` 退场动画；
  - 保留 `1.3.27` 的多条普通公告「还有 X 条公告 / 收起」内联折叠。
- **验证**：本地 `:app:compileDebugKotlin` 编译通过；iQOO 13 真机视觉、闪烁光标与触觉反馈尚未实测（未验证）。

---

# 1.3.27 / 121（全局设计系统统一、认证/考试/空教室/作业修复及大文件拆分）

- **统一设计系统与公共组件（`CampusPalette.kt` / `CampusDesignTokens.kt` / `CampusComponents.kt` / `SettingsCapsule.kt` / `CampusClock.kt`）**：
  - 统一语义色（`success` / `warning` / `danger` / `link` / `disabled` / `pressed` / `selectedState`）与品牌专用色（浅色欢迎页副标题提深为 WCAG AA 对比度的 `#20765E`），清理全仓分散的 `#187449` / `#7DD7A0` 硬编码；
  - 新增 `CampusTypography`、`CampusSpacing`、`CampusShapes`、`CampusCard`、`CampusListGroup`、`CampusListRow`、`CampusDivider`、`CampusButton`、`CampusSegmentedControl`、`CampusRefreshButton`、`CampusStatusBadge`、`CampusEmptyState` 与无额外依赖的 `CampusVectorIcons`；
  - 移除 `settingsCapsule(panel)` 无效的 `outline` 参数；将 `schoolAuthButtonSize()` 重命名为 `campusPrimaryButtonSize()`；
  - 新增生命周期感知时钟 `CampusClock`（`Asia/Shanghai`、`rememberCampusToday` / `rememberCampusMinuteClock`），后台暂停、回前台校准。
- **欢迎页、登录流程与转场修复（`MainActivity.kt` / `QqAccountRepository.kt` / `CampusAccountOnboarding.kt` / `AuthFormComponents.kt` / `AuthStepMotion.kt` / `WelcomeAnimatedScreen.kt`）**：
  - 为欢迎页与登录层补充 `blockChromeTouches()` 兄弟底层拦截，修复点击穿透至主页/设置页按钮的问题；
  - 对齐非欢迎页登录层与底层页面转场：进入登录页时底层原地淡出、登录层 5% 侧滑淡入；退出时登录层 5% 侧滑淡出、底层原地淡入（保留欢迎页原地仅淡入淡出例外）；
  - 移除「正在打开 QQ 授权」与「正在打开 QQ 授权绑定」提示行；拆分 `qqBusy` / `emailBusy`，仅在 QQ 按钮满饱和蓝底上居中播白色转圈，其余控件保持原色静止禁点；
  - 欢迎页移除逐字震动、遵循系统动画开关、后台暂停动画、弱化光标呼吸并修正「多校区实时可用」文案；
  - 设置密码页首个输入框 IME Next 聚焦确认密码框；密码显隐按步骤隔离并重置；密码登录切验证码登录后返回回到密码登录页；异步回调增加 `authAttemptGen` 守卫；密码规则文案修正为「不能为常见弱密码或与邮箱相同」。
- **首页、日常、功能、我的、设置与扫一扫优化**：
  - 首页（`CampusHome.kt` / `HomeNotices.kt` / `HomeCards.kt`）去除普通公告阴影与置顶渐变描边，普通公告中性化，多条普通公告默认保留第 1 条并在标题行右侧内联提供「还有 X 条公告 / 收起」；取消课程卡片持续闪烁圆点，正常在线状态隐藏「最近同步」；统一摘要与服务文案（「待交作业 / 前往同步 / 未来 14 天 / 非实时通知 / 全部 / 空教室 / 班车」）；
  - 日常频道统一接入 `CampusSegmentedControl` 与 `CampusRefreshButton`；修复作业 `nearestPending` 排序逻辑与重复数量胶囊；修复考试页跨天更新、待考计数口径一致及当天结束时间判断；修复空教室跨时段重复统计（`countUniqueRooms`）与历史快照日期筛选；
  - 功能页（`CampusHubPages.kt` / `BusinessNavigation.kt`）重建为 27dp 原生分组列表，统一展示名与内外箭头；我的页（`MyPage.kt`）复用统一列表组件并保留无标题/无背景卡头部；
  - 权限管理迁出至 `PermissionSettingsPage.kt`，移除文本 `"›"` 与不可点行箭头；`NativeSettings.kt` 文本 `"↗"` 改为矢量箭头；
  - 扫一扫结果页（`CampusScanner.kt`）移除多余阴影与重复复制按钮（网页链接卡片右上角提供复制图标 + 主「打开链接」+ 次「重新扫描」+ 轻量「选择图片」；普通文本主「复制结果」）；
  - `MyPage.kt` 与 `CampusEditProfilePage.kt` 头像改为按实际展示像素解码，URL+尺寸键控内存缓存且禁用持久磁盘缓存。
- **测试与验证**：
  - 新增/更新 `AcademicExamsTest`、`AcademicRoomsTest`、`BuptUcloudAndSessionTest` 回归测试；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（46 files / 180 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug` 与 `:app:assembleDebug`；iQOO 13 真机测试尚未执行（未验证）。

---

# 1.3.26 / 120（品牌纯色欢迎页、固定顶栏图标形变及扫一扫结果页与快启优化）

- **欢迎页品牌纯色统一（`CampusAccountOnboarding.kt`）**：
  - 舍弃其余三种轮播配色，全欢迎页统一为 Campora 官方品牌视觉色板（浅色暖纸白 `#F6F4EF` + `#0E4F43` / `#299D7C`；深色 `#101917` + `#2EC492` / `#F4F1E8`），同步调整品牌绿手账方格与底部操作卡边框色阶，使页面整体协调统一。
- **登录流顶栏模糊与固定按钮（`CampusAccountOnboarding.kt` / `CampusFixedHeader.kt` / `MainActivity.kt`）**：
  - 表单页在 `.spatialBlur(1f, top = true, bottomEnabled = false, topHeight = topSpace)` 上叠加与设置页完全一致的 `CampusPageHeaderBackdrop(78.dp)` 渐变遮罩；
  - 未登录点击「账户与安全」进入登录流时由根层 `CampusFixedHeader` 接管顶部左上角 `48.dp` 圆形按钮（按钮始终固定在原位不随页面滑动，也不消失，并由 `HeaderMorphIcon` 同步实现 `≡` ↔ `←` 矢量形变或保持 `←` 不动）。
- **扫一扫结果页、上下帘幕过渡与快启加速（`CampusScanner.kt` / `PreviewStability.kt` / `PreviewStabilityTest.kt`）**：
  - 扫码成功后保留底层暂停相机画面，结果页通过 `VerticalCurtainShape` 从上到下平滑展开（`300ms`），点击「重新扫描」从下到上平滑收起（`260ms`），未覆盖区域直接露出相机页面；
  - 结果页重设计为 `27.dp` 圆角 `settingsCapsule` 结果卡（含结果类型徽章、多码切换与已复制反馈）、`54.dp` 全圆角操作胶囊与顶部 `spatialBlur` + `CampusPageHeaderBackdrop(78.dp)`；
  - 新增 `PreviewReveal.fastScanner()`（`3 帧 / 55ms` 快启门槛）并将黑幕渐隐缩短至 `80ms`，显著缩短启动到相机平稳的过渡等待时间。
- **测试与验证**：
  - `PreviewStabilityTest` 补充 `fastScannerRevealsAfterThreeRapidFrames` 单测；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（46 files / 178 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；iQOO 13 真机交互与相机冷启耗时尚未实测（未验证）。

---

# 1.3.25 / 119（扫一扫）

- 新增 Micro QR、矩形 rMQR、MicroPDF417 与端正单码图的 MaxiCode 识别。相机和相册均在设备上处理，微信小程序菊花码、抖音圆码等专有码暂不支持。
- 相机启用连续对焦，复用灰度缓冲，轮换快速与增强识别。同帧多码优先显示靠近中心的结果，保留最多 12 个不同内容。
- 相册支持透明底图片，减少整图旋转和重复解码。保留原有解码器作为回退。
- 自动检查见 [Actions](https://github.com/ChenDNDN/Campora-Android/actions/workflows/build-apk.yml)。真机识别率、耗时与覆盖安装未验证。

---

# 1.3.24 / 118（欢迎页与登录流组件、模糊顶栏及页面转场全站对齐）

- **QQ 官方企鹅图标与按钮 / 输入框 / 卡片统一（`brand_qq_symbol.png` / `CampusAccountOnboarding.kt` / `CampusAppAccountPage.kt`）**：
  - 将官方视觉素材 `03_qq_symbol.psd` 裁剪导出为 `res/brand/drawable-nodpi/brand_qq_symbol.png`（`108×128`），在 `54.dp` QQ 蓝 (`#12B7F5`) 胶囊栏直接展示（无白色圆托底），移除旧手绘 `QqPenguinGlyph` 与无用导入；
  - 欢迎页与登录/注册流所有按钮（含欢迎页「跳过」大胶囊）统一使用 `Modifier.schoolAuthButtonSize()`（`54.dp` 高）与 `CampusCenteredButtonText`（`17.sp` `Medium`）；表单输入框改为与 `SchoolCredentialField` 一致的 `54.dp` 全圆角胶囊输入框（`AuthCapsuleField`），密码规则卡片改为 `Modifier.settingsCapsule(...)`（`27.dp` 圆角）。
- **返回按钮、顶部模糊、无固定白边滚动与欢迎页退出（`CampusFixedHeader.kt` / `CampusAccountOnboarding.kt`）**：
  - 抽出 `CampusHeaderBackDisc`，登录流左上角返回按钮复用全站统一的 `48.dp` 圆盘与 `HeaderMorphIcon` 自绘 `26.dp` 矢量返回箭头；
  - 表单页取消外部固定顶/底区域，接入与 `NativeSettings` 一致的 `.spatialBlur(1f, top = true, bottomEnabled = false, topHeight = topSpace)` 顶部模糊，并将 `AuthLegalFooter` 放进可滚动容器末尾（平时居底、弹键盘不粘白边）；欢迎页按下系统返回手势调用 `activity?.finish()` 直接退出应用。
- **全站转场动画统一（`CampusAccountOnboarding.kt` / `MainActivity.kt`）**：
  - 新增 `AuthStepMotionLayers`，邮箱 ↔ 验证码 ↔ 设置密码/输入密码步骤切换采用与主界面/设置页一致的 `PageMotion` 5% 横向侧滑 + 50/50 淡入淡出弹簧曲线（带 `bg` 实底防漏主页）；唯一例外是欢迎页（`WELCOME` ↔ `EMAIL` 及跳过退出欢迎页）保持原地不动仅淡入淡出；同步为 `authOverlayOpen` 补齐 5% 侧滑 + 淡入淡出动画。
- **测试与验证**：
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；真机交互与视觉效果尚未实测（未验证）。

---

# 1.3.23 / 117（欢迎页视觉、QQ 蓝栏、无透底转场及账户安全统一流）

- **首屏欢迎页视觉与交互打磨（`CampusAccountOnboarding.kt` / `MainActivity.kt`）**：
  - 保留第 1 组 Campora 品牌绿，其余 3 组轮播主题切换为莫兰迪海盐蓝、暮色紫与赤陶暖杏；第 4 句主标题精简为「作业日程不错过」；
  - 欢迎标题加入 `Modifier.weight(1f, fill = false)`，右侧跳动圆点使用 `Modifier.requiredSize(...)`，避免长句挤压圆点变形；背景增加 `24.dp` 极细手账本方格；
  - 所有欢迎页按钮对齐 `48.dp` 胶囊规范，「使用 QQ 账户继续」改为 QQ 蓝 (`#12B7F5`) 胶囊栏 + 白底红围巾 QQ 企鹅图标；在 `WELCOME` 步骤拦截系统返回手势，需完成登录或点击「跳过」才可进入主页。
- **表单排版、无透底淡入淡出与错误提示（`CampusAccountOnboarding.kt`）**：
  - 步骤切换采用不透明新页 `220ms` 淡入覆盖后撤出旧页，无需额外画布背景且消除切页漏出主页帧的问题；顶部左上角 `48.dp` 返回按钮同步淡入淡出；
  - 表单主体在顶栏与底部之间垂直居中，`使用条款 · 隐私政策` 固定于底部安全区上方；错误与状态提示移至输入框正下方并配带圈小 `i` 图标（`AuthStatusHint`）。
- **「账户与安全」与退出跳转统一（`CampusAppAccountPage.kt` / `NativeSettings.kt` / `MainActivity.kt`）**：
  - 删除旧版未登录内嵌认证面板；未登录时点击「账户与安全」直接进入与注册/登录一致的全屏认证流；已登录用户退出或注销账户后自动关闭设置并返回「我的」页面。
- **测试与验证**：
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；真机视觉与手势交互尚未实测（未验证）。

---

# 1.3.22 / 116（全新多步骤账户引导与认证流、法务重设计及 Glasmio 0.1.7 · 本地未提交）

- **全新首屏欢迎与多步骤邮箱 / QQ 认证（`CampusAccountOnboarding.kt` / `CampusAppAccountPage.kt` / `CampusAccountDialogs.kt` / `CamporaCloudApi.kt` / `QqAccountRepository.kt` / `CampusHaptics.kt`）**：
  - 首屏欢迎页参考 ChatGPT 风格打字机渐变画布 + 底部操作卡片，使用适配多高校与未选学校的通用校园轮播文案，打字机逐字输出时触发 `CLOCK_TICK` 轻触震动（退格静默，受设置内「触觉反馈」开关控制），依次提供「使用 QQ 账户继续」「使用电子邮件继续」「跳过」三个带图标胶囊按钮；
  - 「使用电子邮件继续」进入多步骤极简表单（电子邮箱 → 6 位验证码 → 设置/确认密码，或已设密码用户直接进入密码登录），顶部左上角统一提供与主界面一致的 `48dp` 返回按钮，底部显示可点击的 `使用条款 · 隐私政策`，「或」下方保留「使用 QQ 账户继续」并弹出 `QqConsentDialog`（不同意直接关闭）；
  - 设置密码阶段支持 8–64 位且包含字母/数字/符号至少两类的强密码策略实时校验、返回时「此时退出不会保存进度」二次确认、以及「稍后设置密码」免密完成注册（后续可在「我的 → 账户与安全」的「设置登录密码」补设）；未登录状态下的「账户与安全」同步复用同一套多步骤认证流程。
- **服务端邮箱验证码与免密注册支持（`Campora-Cloud/server/main.py` / `tests/test_api.py`，本地未推送）**：
  - 新增 `/v1/auth/email/start`、`/v1/auth/email/verify`、`/v1/auth/email/complete` 接口、`email_codes` 数据表、`CAMPORA_SMTP_*` 发信逻辑与 `validate_password_policy()`，并支持免密用户首次通过 `/v1/me/password` 补设密码（需在 ECS 配置 `CAMPORA_SMTP_*` 环境变量后方可在真实环境发信，实机与线上邮件发送**未验证**）。
- **扫一扫界面优化（`CampusScanner.kt`）**：
  - 顶部「扫一扫」标题容器固定 `48.dp` 高度居中并与左侧返回按钮水平中线严格对齐（`17.sp` SemiBold）；未授权相机与本地解码中状态改为 Campora `24.dp` 圆角卡片 + 胶囊按钮；底部选图与手电筒按钮抬高至导航栏上方 `28.dp` 并居中对齐（未授权相机时居中显示「从相册选图」胶囊按钮）。
- **原生法务阅读器与排版升级（`LegalWebPage.kt` / `assets/legal/*.html`）**：
  - `LegalHtmlParser` 新增 `LegalBlock.Highlights` 解析 `<div class="highlights">` 2×2「核心要点速览」卡片矩阵，并升级 `Eyebrow` 胶囊与卡片层级；
  - `LegalDocumentStore.normalizeVersion()` 同步支持替换页脚 `Campora · Version ...` 版本号。
- **三份法务正文对齐 `1.3.22` 最新实现**：
  - 《隐私政策》补充教学云 Cookie 优先（`iClass-token` / `iClass-uuid`、受限 `WebView` + `localStorage` 捕获）、移动教务内存 `CookieJar`、账户安全页统一管理 QQ 解绑及 Android 16 Live Updates / OriginOS SuperX 权限边界；
  - 《使用条款》对齐沙河/西土城路校区空教室、教学云附件及离线备份隔离边界；
  - 《开源许可》更新为 `1.3.14+` 全量 R8 优化混淆与资源裁剪说明，并补充 `byrdocs/bupt-auth`、`Yokumii/bupt-api-collected`、`5upernova-heng/ucloud_plus` 社区协议鸣谢与 `ChenDNDN/Campora-Android` 仓库地址。
- **官网法务页同步与 CSP 修复（`Campora-Cloud/website/*.html`，本地未推送）**：
  - 修复三份法务页 `<meta http-equiv="Content-Security-Policy">` 补充 `connect-src https://api.campora.cn;`，解除浏览器端实时拉取 `/v1/app/version` 拦截，并让顶部与底部同时随 `.legal-app-version` 同步更新；
  - 采用 Apple 法务中心风格（2×2 核心要点速览 + 独立圆角分组卡片 + Scroll-Spy 目录高亮）。
- **Liquid Glass 依赖升级（`third_party/glasmio` `v0.1.7` / `gradle/glasmio-tab-icons.patch`）**：
  - 将 `third_party/glasmio` 子模块升级至 `v0.1.7`（`43e47b5`），并基于新版 `GlassBottomBar.kt` 重新变基 `gradle/glasmio-tab-icons.patch`，完整保留 `LocalNavigationLensIcon`、胶囊内经典实心图标与外部镂空图标及 Android 12 裁剪回退；`v0.1.7` 引入的新光学着色器/Backdrop 缓存与真机视觉表现待实机验收（未验证）。
- **测试与验证**：
  - `LegalWebSyncTest` 补充 `LegalBlock.Highlights` 解析与顶部/底部双版本号正则替换单测；`CamporaCloudApiTest` 与 `QqAccountRepositoryBehaviorTest` 补充密码策略校验与多步骤邮箱免密注册单测；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；`Campora-Cloud` 后端 `python -m py_compile` 通过（本地未安装 `pytest`）；真机交互、线上网页与 SMTP 邮件发送尚未实测（未验证）。

---

# 1.3.21 / 115（空教室稳定性/西土城路校区命名、教学云会话捕获加固与官网预览/法务双端版本号同步）

- **空教室查询与西土城路校区命名修复（`MobileAcademic.kt` / `MobileAcademicModels.kt` / `AcademicRoomsPage.kt`）**：
  - `MobileAcademic` 新增针对教务域名的内存 `CookieJar`（随会话清理），使用无片段 `Referer: .../sjd/`，并在空闲教室接口出现网关偶发异常时自动短延迟重试一次；
  - `MobileAcademicModels.rooms()` 对夜间无节次的 `[{"CLASSROOMS":{"array":false}}]` 占位响应直接跳过并返回 0 节次，不再误报解析异常；
  - `AcademicRoomsPage` 修正切换校区在 `mobile.busy` 期间漏触发自动查询的问题，并将分段按钮文案「西土城」改为「西土城路校区」。
- **教学云会话捕获加固（`BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt`）**：
  - `extractUcloudCookies()` 兼容读取 `UCLOUD_HOME_URL` 与 `UCLOUD_ASSIGNMENTS_URL` Cookie，`decodeJwtMeta()` 兼容剥离可选 `bearer ` 前缀；
  - `mintUcloudSessionViaWebView()` 放宽 CAS 跳转等待并在检测到登录密码框时才提前结束，同时补充从 `localStorage`（`iClass-token` / `saber-access-token` / `iClass-uuid`）提取会话；`BuptWebViewerPage` 补齐页面加载后延迟捕获 Cookie 兜底。
- **官网同步（`Campora-Cloud`）**：
  - `privacy.html`、`terms.html`、`licenses.html` 顶部与底部 `<footer>` 均绑定 `.legal-app-version`，随 `/v1/app/version` 返回的 `latestVersionName` 同步刷新；
  - `website/index.html` 手机预览框按 `1.3.21` 实际 App 界面（置顶公告卡、正在上课、校园服务 4 宫格、空教室「沙河/西土城路校区」与作业/我的）重新绘制。
- **测试与验证**：
  - `MobileAcademicModelsTest` 与 `BuptUcloudAndSessionTest` 补充 `array:false` 占位解析、断续异常重试与 `bearer ` 前缀 JWT 解码测试；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机空教室、教学云作业与覆盖安装待 CI 发布包验收（未验证）。

---

# 1.3.20 / 114（同步仓库更名为 `ChenDNDN/Campora-Android`）

- **仓库地址与客户端内置链接同步（`CamporaCloudApi.kt` / `CampusFixedHeader.kt` / `NativeSettings.kt` / `assets/legal/*.html` / `README.md` / `docs/TASKS.md`）**：
  - 将反馈问题、帮助中心、备用 Release 下载链接、离线法务页仓库与 Issues 链接统一迁移至 `https://github.com/ChenDNDN/Campora-Android`；
  - 同步更新 `CamporaCloudApiTest.kt` 校验默认兜底下载链接与本地 Git 远端地址，历史版本条目保留原始记录；
  - 关联私有后端与官网仓库 `Campora-Cloud` 同步更新默认 `GITHUB_REPO`、`DEFAULT_APP_VERSION.downloadUrl` 及官网页面链接。
- **测试与验证**：
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机覆盖安装与外链跳转待 CI 发布包验收（未验证）。

---

# 1.3.19 / 113（学期下拉选择器、空闲教室优化重构与教学云作业 Cookie 重设计）

- **点选式下拉学期选择器（`AcademicPages.kt` / `AcademicExamsPage.kt`）**：
  - 将原先横向滑动切换的 `AcademicTermPicker`（以及考试安排页、离线成绩列表内的横向 `CampusPillChip` 行）重构为单行胶囊触发栏 + `CampusOverflowMenu` 垂直下拉列表（左标题、右当前学期与旋转箭头对齐）；
  - 彻底消除与 `DailyPager` 横向翻页的手势冲突及多学期左右滑动不便；支持「当前学期 · <学期ID>」提示、选中勾选状态与垂直滚动（最高 `320.dp`）。
- **空闲教室查询与解析优化（`MobileAcademic.kt` / `MobileAcademicModels.kt` / `MobileAcademicRepository.kt`）**：
  - 对照参考客户端调整 `todayClassrooms` 请求为 `POST`（附带 `Referer: .../sjd/#/restClassroom`、`Cache-Control: no-store` 与 `token` 请求头）；
  - 新增 `parseMobileResponse()` 检测学校网关拼接返回的尾部 `code != "1"` 错误 JSON，避免把错误载荷传给解析器；
  - 放宽 `MobileAcademicModels.rooms()` 对非 1–14 节次名、服务端 `NODETIME`、`{"array":false}` 空占位对象、`JSONArray` 以及 `、` / `\n` 分隔符的兼容，并放宽安全错误提示长度至 72 字符。
- **空闲教室页面重构对齐「日常」规范（`AcademicRoomsPage.kt` / `AcademicPages.kt`）**：
  - 将原 `AcademicPages.kt` 中旧版 `Rooms()` 独立移出至 `AcademicRoomsPage.kt` 并对齐「班车 / 考试 / 课表」风格；
  - 去掉顶部冗余 `CacheNotice` 卡片与红色日期字样，顶部第 1 行采用 `44.dp`「沙河校区 | 西土城」分段胶囊 + `44.dp` 圆形刷新钮，第 2 行为 `44.dp` 胶囊搜索框，第 3 行为「仅看当前起」与「避开我有课（自动读取当日非隐藏课表）」筛选项；
  - 增加 `24.dp` 摘要概览卡与节次折叠卡片（默认展开首个匹配节次，搜索时全部展开），卡片内按教学楼分组并用 `FlowRow` 展示简洁「教室号 + 容量」胶囊，底部使用统一 `CampusHintNote` 来源说明。
- **教学云作业对齐 `ucloud_plus` 与日常 `24.dp` 规范重设计（`BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt` / `BuptUcloudClient.kt` / `BuptUcloudRepository.kt` / `Data.kt` / `AcademicAssignmentsPage.kt` / `MainActivity.kt`）**：
  - **Cookie 优先会话链路**：参考 `5upernova-heng/ucloud_plus` 彻底移除对 OAuth Basic Auth 与构建期 `CAMPUS_UCLOUD_CLIENT_ID` 的阻塞要求；新增 `BuptWebSessionBridge.mintUcloudSessionViaWebView()` 利用本地加密保存的 `auth.bupt.edu.cn` 会话凭证在后台受限 WebView 自动签发 `iClass-token` + `iClass-uuid`，并在访问 `BuptWebViewerPage`（`ucloud.bupt.edu.cn`）时通过 `onUcloudSessionCaptured` 实时回写最新 Cookie 会话，支持 JWT 载荷回退解析（`exp` / `user_id`）；
  - **接口协议与附件下载对齐**：`BuptUcloudClient` 在 `/ykt-site/...` 接口统一仅发送 `Blade-Auth` 请求头，`POST /ykt-site/work/student/list` 请求体补齐 `userId`；新增 `UcloudResource`、`resourceLinks` 与 `resourceDownloadUrl()`（按 `md5(resourceId + salt)` 生成 `oauthKey`）；`BuptUcloudRepository` 对齐当前在修课程并采用有界并发（`Semaphore(4)`）批量拉取各科作业；
  - **日常 `24.dp` 旗舰作业页面与冗余清理**：将原 `AcademicPages.kt` 内 `AcademicList` 与未使用的 `Snapshot()`（旧版考试/作业页）清理，在 `AcademicAssignmentsPage.kt` / `MainActivity.kt` 提供顶部 `44.dp` 分段状态胶囊（「全部 | 待完成 | 已完成」）+ `44.dp` 刷新按钮 + 「教学云 ↗」、课程下拉筛选 `CampusOverflowMenu`、作业概览摘要卡与带语义色条的统一 `24.dp` 作业卡片；点击单条作业平滑展开详情、得分/评语、可点击下载附件胶囊及直达 `assignmentDetails_fullpage` 的跳转入口；同步移除 `SchoolAccountPage.kt`、`NativeSettings.kt`、`CampusHubPages.kt` 中重复的旧版「教学云同步 / 免密查看教学云作业 / 前往官方教学云」入口及 `CampusHome.kt` 旧版免密提示文案。
- **测试与验证**：
  - `MobileAcademicModelsTest`、`AcademicRoomsTest` 与 `BuptUcloudAndSessionTest` 覆盖学期选项逻辑、`POST` + `Referer`、拼接错误 JSON、`{"array":false}`、当日课程有课节次过滤、`ucloud_plus` Cookie/JWT/MD5 下载链接、`Blade-Auth` + `userId` 载荷及作业筛选逻辑；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13（Android 16 / OriginOS）真机下拉学期切换、空闲教室新版界面/查询、教学云 WebView SSO 免配拉取、附件下载及覆盖安装尚未实测（未验证）。

---

# 1.3.18 / 112（修复常规公告下线再上线后无法再次显示问题）

- **常规公告关闭状态与再上线联动修复（`CamporaCloudApi.kt` & `Campora-Cloud`）**：
  - 客户端 `CamporaCloudNotice` 新增复合关闭键 `dismissKey`（`"$id:$publishedAtSec"`），本地持久化不再只锁死静态 `id`（同时兼容 `CamporaCloudMetaState` 直接按原始 `id` 构造的过滤语义）；
  - `CamporaCloudRepository.refreshNoticesIfStale()` 在拉取成功后自动调用 `reconcileDismissed()` 清理已下线或已删除公告的过期关闭记录（含本地存储读取先后竞态保护）；
  - 服务端 `Campora-Cloud`（`38354a3`）在 `/v1/admin/notices/{id}/toggle` 从下线恢复为上线（`0 -> 1`）及编辑恢复上线时同步更新 `published_at`，确保即使用户未在公告下线期间打开 App，重新上线后也能立即恢复显示。
- **测试与验证**：
  - `CamporaCloudApiTest` 新增 `dismissedNoticeReappearsAfterOfflineOrRepublishWithNewPublishedAt`；`Campora-Cloud` 新增 `test_notice_reactivation_updates_published_at`（`pytest -v server/tests/test_api.py` 11 passed）；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 162 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 阻断错误）与 `:app:assembleDebug`；iQOO 13（Android 16 / OriginOS）真机常规公告关闭与控制台下线再上线联动恢复显示待 CI 签名版发布后验收（未验证）。

---

# 1.3.17 / 111（重构认证按钮绝对居中、推倒重设计置顶公告样式与首页公告展开顶部锁定）

- **认证与全宽主按钮绝对居中（`SettingsCapsule.kt` / `SchoolLoginPanel.kt` / `NativeSettings.kt` / `MobileAcademicPage.kt` / `CampusHome.kt`）**：
  - 新增 `CampusCenteredButtonText` 与 `SchoolAuthButtonContentPadding`（移除 Material3 按钮默认上下 `8.dp` 挤压，显式设置 `lineHeight = fontSize`、`PlatformTextStyle(includeFontPadding = false)` 与 `LineHeightStyle(Center, Trim.Both)`）；
  - 重构 `CampusActionSpinnerButton`：去掉原 `AnimatedContent` 固定 `Modifier.height(26.dp)` 约束，外层改用 `Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp))` 并在全部 3 个状态（常规 / 认证中 / 成功对勾）内部各以居中容器约束对齐，同步校准「选择学校」「前往统一身份认证」「获取验证码」「刷新全部」「去认证」等全宽按钮。
- **置顶公告卡片推倒重设计（`CampusHome.kt`）**：
  - 彻底去除此前「左侧粗竖条 + 圆形字母徽标」的堆叠结构；
  - 置顶公告（不可关闭）采用编辑部提示卡美学：顶部轻量胶囊眉栏（自绘矢量图钉图标 `NoticePinGlyph` + 语义级别标签 + 右侧发布日期），卡片在标准底色上叠加极克制的语义柔光渐变与 `0.75.dp` 细亮边，更大字阶（`16.5.sp` 标题 / `14.sp` 正文）突出重要层级；
  - 普通公告（可关闭）保持纯净卡片 + 语义小圆点 + 右上角轻巧关闭按钮，视觉主次清晰。
- **刷新公告自动下推与顶部锁定（`CampusHome.kt` / `CampusPagePrimitives.kt` / `CamporaCloudApi.kt` / `MainActivity.kt`）**：
  - `CamporaCloudRepository` 新增节流刷新 `refreshNoticesIfStale(minIntervalMs = 30_000L)`，首页进入与 `ON_RESUME` 返回前台时按 30 秒冷却静默刷新公告；
  - `Page` 支持可选 `state` 与 `verticalSpacing`，`CampusHome` 在 `LazyColumn` 第 0 项永久锚定 `home-cloud-notices` 槽位（空列表时高度和间距均为 0），公告到达或变化时通过 `AnimatedVisibility(expandVertically)` + 全局 `animateItem()` 平滑将现有首页卡片整体下推；若用户当前停留在首页顶部附近，则自动锁定 `scrollToItem(0, 0)`，确保刷新完成后仍停在最上方（若已下滑阅读则不强行打断）。
- **测试与验证**：
  - `CamporaCloudApiTest` 新增 `refreshNoticesIfStaleRespectsCooldownAndProtectsPinnedNotices`；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 161 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 阻断错误）与 `:app:assembleDebug`；iQOO 13（Android 16 / OriginOS）真机按钮文字居中、置顶公告新样式、公告展开下推置顶效果及覆盖安装待 CI 签名版发布后验收（未验证）。

---

# 1.3.16 / 110（修复认证按钮动画、法务版本号同步、班车页面闪失、登录单屏精简与置顶公告控制）

- **认证按钮动画与对齐修复（`SchoolLoginPanel.kt`）**：
  - 移除 `CampusActionSpinnerButton` 内层 `AnimatedContent` 的 `fillMaxWidth()`，并改用 `requiredSize(20.dp)` / `requiredSize(24.dp)` 固定加载转圈与完成对勾画布尺寸，修复加载转圈与「正在认证…」左偏及对勾横向拉伸变形问题。
- **法务文档版本号实时同步（`LegalWebPage.kt` & 官网 `Campora-Cloud`）**：
  - `LegalDocumentStore.loadOrFetch()` 强制使用 `CacheControl.FORCE_NETWORK` 拉取官网法务页，并通过 `LegalDocumentStore.normalizeVersion()` 将 `适用版本` / `{{VERSION}}` 统一对齐为当前 `BuildConfig.VERSION_NAME`；同步更新官网 `privacy.html`、`terms.html`、`licenses.html` 从 `https://api.campora.cn/v1/app/version` 实时读取最新版本。
- **登录页单屏重设计与精简（`CampusAppAccountPage.kt` / `CampusAccountDialogs.kt`）**：
  - 收紧登录/引导页顶部品牌区、表单间距（`AccountInputField(compact = true)`）与 `46.dp` 操作按钮，标准手机无需滑动即可一屏完整展示；
  - 删除登录前后「隐私政策」与「撤回 QQ 授权」胶囊入口及撤回确认弹窗；
  - 使用支持换行的 `AnnotatedString` + `LinkAnnotation.Clickable` 渲染「已阅读并同意《用户协议》《隐私政策》《QQ互联SDK声明》」，窄屏自动换行不再尾部省略。
- **班车时刻表稳定加载（`Data.kt` / `CampusHubPages.kt`）**：
  - `CampusViewModel.init` 改为与 `repo.load()` 并发加载 `_reference`，`Bus()` 增加 `produceState` 兜底读取内置 `bus_schedule.json` 资源，并将 `remember` 键从 `JSONArray` 引用改为 `(from, arrayLen, schedule != null)`，修复切换校区或重进页面时班车内容偶发消失问题。
- **首页公告样式、丝滑关闭与置顶不可关闭（`CampusHome.kt` / `CamporaCloudApi.kt` & 控制台）**：
  - 非置顶公告关闭后持久化记录至 `SharedPreferences("campora_cloud_meta")`，不再重启回弹；合并公告列表为单个 `LazyColumn` item 并将间距纳入 `AnimatedVisibility` 内，消除关闭后列表跳动；新增左侧语义色条与等级徽标；
  - 置顶公告（`notice.pinned`）在 App 中隐藏关闭按钮且不可被关闭；同步在 `Campora-Cloud` 服务端与双端控制台新增单条置顶/取消置顶与置顶排序（`↑` / `↓`）控制（`3084ada`，待服务器执行 `deploy.sh` 上线）。
- **测试与验证**：
  - 新增 `LegalWebSyncTest.normalizeVersionUpdatesHardcodedAndSpanVersions` 与 `CamporaCloudApiTest.pinnedNoticesCannotBeDismissedWhileNormalStayHidden`；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 160 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 阻断错误）与 `:app:assembleDebug`；iQOO 13（Android 16 / OriginOS）真机各页面动画、单屏适配与覆盖安装待 CI 签名版发布后验收（未验证）。

---

# 1.3.15 / 109（修复北邮沙河空闲教室 campusId、补齐空闲教室页刷新栏与错误透传）

- **沙河校区空闲教室修复（`MobileAcademic.kt`）**：
  - 经实机抓包与移动教务接口实测核验，`todayClassrooms` 接口中沙河校区实际 `campusId` 为 `"04"`（原代码误传 `"02"` 会触发学校服务端返回 `error!服务器内部错误~`）。新增 `mobileCampusId(campus)`，将 `xitucheng` 映射为 `"01"`、将 `shahe` 映射为 `"04"`。
- **空闲教室页刷新交互与错误透传（`AcademicPages.kt` / `MobileAcademicRepository.kt`）**：
  - `Rooms()` 接入 `AcademicRefreshStatus` 刷新栏与单独失败提示（与成绩/考试页一致），无需再退回「教务查询」设置页刷新；
  - `MobileAcademicRepository` 新增 `mobileErrorStatus(error)`，对解析异常或学校服务端明确错误提示不再统一覆盖为「请检查网络或登录状态」。
- **测试与验证**：
  - `MobileAcademicModelsTest` 新增 `mobileCampusId` 映射、真实沙河教室响应解析及异常载荷边界单测；
  - 本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 158 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`（0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13（Android 16 / OriginOS）真机沙河空闲教室查询与覆盖安装待 CI 签名版发布后验收（未验证）。

---

# 1.3.14 / 108（大文件按领域职责拆分与全量 R8 混淆优化）

- **工程结构按领域拆分（#7）**：
  - 保持单 `:app` 主模块与 `cn.campora.app` 根包入口组件（`MainActivity`、`ReminderReceiver`、`SchoolAuthCallbackActivity`）不变以保障覆盖安装兼容，将原超大文件中的独立职责按领域拆分为 6 个文件并清理原文件冗余导入：
    - `MainActivity.kt`（1767 → 760 行）：拆出 `feature/home/CampusPagePrimitives.kt`（167 行，公共 `Page` / `Heading` / `Panel` / `CampusPillChip` / `Local*` 作用域等）、`feature/home/CampusHubPages.kt`（662 行，地图 / 班车 / 我的 / 功能路由 / 通知 / 天气 / 个人记录）与 `feature/academic/AcademicPages.kt`（559 行，课表 / 成绩 / 作业概览 / 空教室与 `visibleCourses`）；
    - `Data.kt`（841 → 480 行）：拆出 `data/CampusBackupRepository.kt`（441 行，`GlassSettingsMigration`、`BackupCodec`、`CampusBackupBuilder` 与 `CampusRepository`）；
    - `QqAccountRepository.kt`（1383 → 1084 行）：拆出 `data/QqSessionStore.kt`（314 行，QQ 常量/合规摘要、账户状态模型及 AES-GCM 本地持久化存储）；
    - `CampusAppAccountPage.kt`（1315 → 869 行）：拆出 `feature/account/CampusAccountDialogs.kt`（494 行，改密/绑定邮箱/改昵称/QQ 隐私弹窗与表单组件）；
    - `NativeSettings.kt`（1092 行）经评估状态耦合度高，维持现状不做无收益拆分。
- **全量 R8 优化混淆与映射产物归档（#8）**：
  - 更新 `app/proguard-rules.pro`：移除 `-dontobfuscate`、`-dontoptimize` 与 `-keep class cn.campora.app.** { *; }`，启用 `-renamesourcefileattribute SourceFile`、`-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations`，保留 QQ Open SDK（`com.tencent.**` 与 `com.tencent.tauth.IUiListener` 实现类）及 `third_party/glasmio` / `AndroidManifest.xml` 自动保护规则；
  - 更新 `.github/workflows/build-apk.yml`：仅在 `main` 签名 Release 构建成功后额外上传 `app/build/outputs/mapping/release/mapping.txt` 至 GitHub Actions Artifact（`Campora-mapping-<version>`，`if-no-files-found: error`），不随公开 Release 页面发布。
- **验证与构建状态**：
  - 本地已通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 157 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`（0 error / 0 warning）、`:app:scanRuntimeLicenses`、`:app:assembleDebug`（91.73 MB / 96,186,537 bytes）、`:app:assembleRelease`（全量 R8 无签名校准包 14.84 MB / 15,558,427 bytes，较 `1.3.13` 同口径 `22,426,901` bytes 缩减约 6.55 MiB / 30.6%；生成 63.43 MB `mapping.txt`，0 条 `missing_rules`）与 Debug/Release APK SFCompose 校验（均 120 规范符号 / 141 别名 / 125 载荷）；
  - iQOO 13（Android 16 / OriginOS）真机覆盖安装、QQ 授权登录回调及完整 R8 Release 运行待 CI 签名版发布后实测（未验证）。

---

# 1.3.13 / 107（账户并发安全与状态机、备份实时导出、提醒解耦、教学云互斥刷新与法务在线同步）

- **账户并发安全、会话状态机与加密 I/O（#1、#5、#6）**：
  - `CamporaCloudClient` 抽出 `CamporaCloudGateway` 接口并改为可取消请求与显式 `CancellationException` 传播；
  - `QqAccountRepository` 抽出 `QqSessionPersistence` 并将 `QqSessionStore`（`SharedPreferences.commit()` + `AndroidKeyStore` AES-GCM）全量迁移至 `Dispatchers.IO + Mutex`，引入序列化写队列、全面管理请求协程并在 `logout()`/`deleteCloudAccount()` 统一取消，配合 `sessionGeneration` 与身份校验彻底杜绝退出或切号后延迟请求恢复旧账户、存储失败时误报成功等问题；
  - 在 `QqAccountState` 引入 `CloudSessionsState` 五态模型（`Idle` / `Loading` / `Loaded` / `Failed` / `SessionExpired`），更新 `CampusAppAccountPage.kt` 明确区分加载失败与「仅当前设备」且未知数量禁用「退出其他设备」。
- **本机备份导出重构（#2）**：
  - 新增 `CampusBackupBuilder` 与 `BackupCodec.encodeValidated`（并为 `MobileAcademicModels` 补齐 `source` 字段），支持基于当前学校与学号作用域导出实时及缓存业务数据（课表、成绩、考试、空教室、教学云作业），自动生成合规脱敏 `accountLabel` 与规范 `source`、递归清除 `mobileLive` 与敏感凭据字段、空数据拒绝导出并准确提示，同时确保跨校/跨账户严格隔离。
- **提醒来源解耦（#3）**：
  - 抽出 `ReminderSyncPolicy` 与 `ReminderSyncSpec`，解除教学云作业与校车提醒对移动教务连接状态（`mobile.connected`）的耦合；断开移动教务仅清除失效的课程/考试提醒而不影响有效的作业与班车提醒；完善通知去重键（含作业 ID）及已提交作业过滤，切换学校或退出认证完整清理旧作用域提醒。
- **教学云会话并发刷新与同步（#4）**：
  - `SchoolIdentityStore` 增加内部同步锁，`BuptUcloudRepository` 抽出 `UcloudApiGateway` / `BuptUcloudCacheStore` 与独立 `TeachingSessionCoordinator`（`Mutex` 防重入刷新、`schoolGeneration` 与学号校验、服务器拒绝时强制绕过本地未过期时间窗口并在彻底失效时清理旧会话），统一同步更新 `CampusViewModel` 与 `BuptUcloudRepository` 会话状态，串行化 `clear()` 与 `bind()` 缓存读写。
- **法务文档缓存优先与在线同步**：
  - 同步更新 `app/src/main/assets/legal/{privacy,terms,licenses}.html` 兜底版本，升级 `LegalWebPage.kt` 支持 `<span class="eyebrow">`、`<code>` 与页脚应用内跳转链接（`/privacy`、`/terms`、`/licenses`），冷开优先展示本机缓存或内置兜底文本并在后台静默通过 HTTPS 从 `https://campora.cn` 校验与更新缓存。
- **自动化测试与构建校验**：
  - 新增 5 组真实行为单元测试（覆盖退出延迟返回、账户切换、撤回授权、实时数据导出与损坏/空备份、作业提醒独立调度、教学云互斥并发与 401/拒绝恢复、活跃设备失败/重试、持久化失败、切校隔离、法务在线解析与异常兜底）；
  - 本地通过 `:app:testDebugUnitTest`（44 组 / 157 项全部通过）、`:app:lintDebug`、`:app:scanRuntimeLicenses`、`:app:assembleDebug`、`assembleRelease`（无签名 R8 包）及 Debug/Release APK SFCompose 资源校验；iQOO 13 真机覆盖安装与功能实测待验证（未测试）。

---

# 1.3.12 / 106

- Liquid Glass 标签栏胶囊内的文字与实心图标共用前景色，浅色模式为 `#1C1C1E`，深色模式为 `#F5F5F7`。胶囊外保留原有文字和镂空图标配色。
- Android 12 / 12L 采用互补裁剪，避免重复绘制标签文字。更新深浅色配色单测，拖动与回弹待真机验证。

---

# 1.3.11 / 105

- Liquid Glass 标签栏按胶囊实际覆盖范围显示经典选中态图标，外侧保留原镂空图标。经典栏和透镜共用绘图逻辑，保留文字配色和玻璃动效。
- 增加深浅色配色单测，Android 12 兼容裁剪和 iQOO 13 动态覆盖待真机验收。构建记录见本次 PR 的 Checks。

---

# 1.3.10 / 104（Android 客户端单模块按领域分包重构）

- **工程结构与包分层重构**：
  - 将原平铺在 `cn.campora.app` 根包下的 51 个主源码文件与 32 个单元测试文件按职责整理至 `design`、`motion`、`navigation`、`data`、`school`、`feature.{academic,home,account,settings,scanner}`、`reminder` 11 个领域子包；
  - 将 `AndroidManifest.xml` 直接声明的入口组件（`MainActivity`、`ReminderReceiver`、`SchoolAuthCallbackActivity`）独立保留于 `cn.campora.app` 根包，`AndroidManifest.xml` 保持零变更以保障覆盖安装与系统广播兼容；
  - 清理遗留空目录 `bupt/`、`tust/`，同步更新 `README.md` 与 `docs/ARCHITECTURE.md` 中的包结构说明。
- **验证状态**：本地已执行 `:app:testDebugUnitTest`（138 项全通过）、`:app:lintDebug` 与 `:app:assembleDebug`；iQOO 13 真机覆盖安装验收待实测（未测试）。

---

# 1.3.9 / 103（首页顶栏与公告动画修复、三页风格统一、高危确认弹窗统一、云端自动同步与文案柔化）

- **首页顶栏标题与公告关闭动画**：
  - 修复 `HomeFloatingHeaderTitle` 与 `CampusPageHeaderBackdrop` 重复叠加水平边距和状态栏内边距导致的标题只显示几个字符就省略的问题；
  - 首页公告改用独立 `LazyColumn` 项配合 `MutableTransitionState` + 弹簧 `shrinkVertically` / `scaleOut` 与下方卡片 `animateItem` 联动，关闭过渡丝滑无跳变。
- **课程表、考试、班车页面风格统一**：
  - 三页统一以课程表为基准：去掉班车页重复大标题与执行日期行，顶部工具条与分段胶囊统一 `44dp` 高、浅灰底槽 + 卡片色浮起滑块（修正考试页反色黑/白块与 38dp 高度差）；
  - 班车页发车地点行固定 `24dp` 高度，彻底消除两校区卡片因「常用校区」微标导致的高度不一致。
- **认证按钮动画与教务登录页修复**：
  - `CampusActionSpinnerButton` 添加 `SizeTransform(clip = false)` 与全宽容器，消除旋转加载与打勾切换时文字周围隐形裁切框；
  - 修复教务查询未连接或连接中时页面底部残留冗余「刷新中」文本的问题。
- **账户与安全、云端自动同步与 QQ 隐私合规**：
  - 「账户与安全」与「编辑资料」分类标题改为 `12.5sp` 半粗体贴近卡片（`6dp` 间距，组间 `20dp`）；
  - 云端账户信息改为进入自动静默同步，移除手动「点击刷新」行，仅同步异常时提供重试入口；
  - 登录/注册页取消 QQ 授权独立弹窗，改为默认未勾选的《隐私政策》与《QQ互联SDK声明》合规勾选框。
- **全站高危确认框与提示文案统一**：
  - 全站 `SchoolConfirmationCard` 及密码验证弹窗统一升级为 `28dp` 圆角 + 底部等宽双圆角胶囊按钮；
  - 补齐「断开移动教务」「删除已保存教务/统一认证密码」「未登录态撤回 QQ 授权」二次确认框；
  - 全面柔化技术化提示文案，使全站表述更自然易懂。
- **验证状态**：待本地单元测试与 CI 阻塞式校验通过后合并发布；iQOO 13 真机验收待实测（未测试）。

---

# 1.3.8 / 102（首页顶栏居中与公告卡片精修、编辑资料云端头像裁剪、账户与安全重构、校际班车重构与控制台增强）

- **首页顶栏、公告卡片、经典底栏与课程抽屉精修**：
  - 首页顶部左右悬浮按钮中间新增居中双行标题（主行品牌/学校简称，副行日期与教学周），移除内容区旧问候块；
  - 首页公告升级为极简原生语义横幅（`22dp` 圆角 + `0.5dp` 细描边，区分 `info` / `warn` / `error` 语义色点、置顶微标、淡底关闭圆钮、默认 3 行点击展开全文及折叠关闭动画）；
  - 修复经典标签栏「我的」图标未选中与选中状态小人头部半径不一致的问题；
  - 修复课程详情抽屉中多行课程名称左侧彩色竖线高度未随行数自适应且与时间行间距不一致的问题。
- **高清 QQ 头像、「编辑资料」页与「账户与安全」重构**：
  - 升级 `qlogo.cn` 头像 URL 规则自动取 `640px` 高清原图；
  - 新增「编辑资料」独立子页（点击「我的」顶部头像昵称区进入），支持相册选图、手势缩放拖拽圆形裁剪、压缩为 `≤512px` WebP 上传至 Campora 云端、一键恢复 QQ 高清头像、清除头像及修改昵称；
  - 重构「账户与安全」页专注账户本身：顶部只读 `Campora ID` 卡片（一键复制与云端同步）、分组「登录方式」（邮箱绑定/解绑、修改密码、QQ 绑定/解绑）、分组「会话与安全」（当前活跃设备数、退出其他设备、隐私政策、撤回 QQ 授权、退出登录）与底部独立高危卡片「注销账户」。
- **校际班车时刻表更新与页面重构**：
  - 删除「8 月 27 日至 9 月 4 日」旧过渡时段，仅保留 2026 年 9 月 7 日起常规时刻表；
  - 重构班车页为「方向切换分段胶囊（默认选中常用校区）+ 发车地点与今日下一班实时倒计时概览卡 + 等宽数字精修周表（今日高亮列与下一班标记）+ 底部乘车提醒与后勤部原通知外链」。
- **服务端 API 与控制台（`campora.cn/admin`）功能增强**：
  - 后端新增头像上传/读取/删除/恢复 QQ 头像、修改密码、活跃会话查询与踢出其他设备接口，以及管理后台用户深度管理（头像/资料/改昵称/重置密码/解绑 QQ/筛选/CSV 导出）、操作审计日志（Audit Log）、系统运行监控与 SQLite 维护（清过期会话/VACUUM/备份管理）、公告置顶/定时/预览与近 7/30 天 SVG 趋势图。
- **验证状态**：待本地与 CI 全量单元测试、`python -m py_compile server/main.py`、阻塞式 `lintDebug` 及固定签名构建确认；iQOO 13 真机验收待实测（未测试）。

---

# 1.3.7 / 101（首页布局与小字提示）

- 全站说明性小字改用圆圈小写 i 图标，与提示文字同色，和第一行垂直居中对齐。
- 首页精简选校和认证引导。课程卡沿用课表配色，集中显示上课状态、倒计时和进度。
- 作业、考试摘要和校园服务入口适配窄屏及大字号，浅色和深色模式同步调整。

# 1.3.6 / 100（经典底栏原底部渐进模糊恢复、「个性化」独立菜单、全站圆圈感叹号小字提示、设置/学校页取消滑动记忆、日常抽屉禁下滑与松手提交、课程表风考试页重构）

- **经典主题标签栏恢复原底部渐进模糊**：
  - `GlassNavigation.kt` 将底部模糊分支独立拆出，恢复原单层 `15dp` 平滑渐进模糊（`smoothstep(extent.y - bottomHeight, extent.y - bottomSolid, p.y)`），同时完整保留顶部 `6dp → 18dp` 两段式渐进高斯模糊与 `.spatialBlur().background(bg)` 图层修复。
- **全站小字提示统一前置透明背景圆圈感叹号 `(!)`**：
  - 新增统一组件 `CampusHintNote`（透明底 `1.1dp` 描边圆形内含 `!`，与小字同色同层级、首行垂直居中对齐），覆盖课表底部、考试底部、班车提醒、应用图标、日常频道、账户与安全、首次引导页、教务/统一认证密码保存、通知与认证错误码说明等全部提示小字。
- **设置页面与学校页面及其全部子页面不保存退出滑动位置**：
  - `NativeSettings.kt` 与 `LegalWebPage.kt` 改用局部 `rememberLazyListState()`，退出后重新进入设置页、学校页或任意子页均从顶端干净展示。
- **日常频道调整抽屉禁止下滑关闭 & 松手确认排序**：
  - `DailyChannelSheet` 关闭 `ModalBottomSheet` 下滑手势（`sheetGesturesEnabled = false`，移除顶部下拉横条，仅通过右上角关闭钮/遮罩/返回退出）；
  - `DailyChannelManagerContent` 改用本地 `draftChannels` 草稿配合父容器级长按拖拽手势，拖动过程中仅跟手实时预览换位、**直到用户松手才正式提交保存**，彻底消除拖动中途自动提交与外层重建抖动。
- **新增「个性化」独立设置菜单（位于「通知」下方）**：
  - 使用既有 `SettingsGlyphs.appearance` 图标新增「个性化」入口，收拢「外观」「标签栏」「应用图标」全部视觉项；「常规」精简为「触觉反馈」「日常频道」，保持 `APK/res/` 42 文件零新增。
- **按课程表风格重构考试页面 (`AcademicExamsPage.kt`)**：
  - 顶部对齐课程表同款胶囊工具栏（「全部 / 待考 / 已结束」分段胶囊 + 刷新圆钮 + 学期切换芯片）；主体采用 `24dp` 旗舰摘要卡与统一考试列表卡，每场考试配课表同源 `courseColor(name)` 左侧 `3dp` 彩色竖条、右侧倒计时/状态胶囊（`今天 / 明天 / 还有 N 天 / 待公布 / 已结束`）及原生图标时间/考场/教师行；底部替换为带 `(!)` 图标的紧凑小字与教务系统外链。
- **验证状态**：本地与 CI 全量单元测试（含新增 `AcademicExamsTest`）、`python -m py_compile server/main.py`、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2` 与固定 V2+V3 签名校验通过；同步发布 GitHub Release `v1.3.6`；iQOO 13 真机验收待实测（未测试）。

---

# 1.3.5 / 99（Campora ID 统一账户体系与首次登录引导、全站渐进模糊根治与统一、右侧紧凑字母栏、日常震动修复与长按拖动排序）

- **`Campora ID` 统一账户体系（邮箱 + QQ + 双向绑定与安全解绑）**：
  - 服务端 `server/main.py` 无损迁移 SQLite `users` 表，新增全球唯一 `account_uid`（`Campora ID`，格式 `CMP-XXXX-XXXX`，老 QQ 用户自动补齐零丢失）、`email` 与 `PBKDF2-HMAC-SHA256`（310,000 次迭代加盐）`password_hash`，开放 `/v1/auth/register`、`/v1/auth/login`（支持邮箱或 `Campora ID` + 密码）、`/v1/account/bind/email`、`/v1/account/bind/qq`、`DELETE /v1/account/bind/{email,qq}`（严格要求至少保留一种登录方式）及 `/v1/account/profile`（修改昵称）；
  - 原「账户」入口与页面正式升级为 **「账户与安全」**，支持一键复制 `Campora ID`、修改昵称、邮箱/QQ 双向绑定与防冲突提示（`409` 拒绝抢占）、安全解绑、退出登录与永久注销；
  - 新增 **首次进入 App 账户注册与登录引导页**（仅首次且未登录时全屏弹出，右上角提供「跳过」胶囊按钮；跳过或登录后持久化记录，不再反复打扰；已登录老用户自动跳过）。
- **全站顶部与底部渐进模糊 100% 统一与根治**：
  - 修正 `MainActivity` 与 `NativeSettings` 中 `.background(bg)` 与 `.spatialBlur(...)` 的 Modifier 包裹顺序，改为外层 `Box` 上的 **`.spatialBlur(...).background(bg)`**，彻底消除透明底采样导致的「大卡片很糊、裸文字/法务页锐字穿透」差异；
  - 主页面、设置首页、全部设置子页与三份原生法务页统一收归 `78dp` 顶栏高度与 `WindowInsets.statusBarsIgnoringVisibility`；
  - `GlassNavigation` 升级为 `6dp → 18dp` 两段式渐进高斯模糊金字塔，并将 `mainHeaderBrush` 中段遮罩调轻至 `48%`，全站顶部与底部渐进模糊更均匀通透。
- **切换学校 & 认证错误码 右侧首字母选择栏精修**：
  - 字母栏靠右收窄至 `18dp`（贴右 `0dp`、列表右边距释放至 `22dp`），改为垂直居中紧凑排布（每格 `15dp` + `1dp` 间距，总高约 `415dp`），水滴放大气泡精准对齐新坐标。
- **「日常」顶栏 3 次震动修复与频道长按拖动排序**：
  - 修复开启触觉反馈后长按日常顶栏频道触发 3 次震动的 Bug（关闭 `combinedClickable` 内置震动并改用普通 `MutableInteractionSource`，短按仅轻震 1 次、长按仅触发 1 次 `LONG_PRESS`）；
  - 「日常频道」管理面板与「设置 › 常规 › 日常频道」移除上下箭头按钮，升级为原生 **长按拖动排序**（三横线拖拽手柄提示、长按浮起缩放与阴影、跨越中线实时换位轻震反馈，并阻止弹窗误下滑关闭）。
- **验证状态**：本地与 CI 全量单元测试（含扩展 `CamporaCloudApiTest`、`PersonalManagementNavigationTest`）、`python -m py_compile server/main.py`、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2` 与固定 V2+V3 签名校验通过；同步发布 GitHub Release `v1.3.5` 与服务端/官网配置；iQOO 13 真机验收待实测（未测试）。

---

# 1.3.4 / 98（设置页及子页顶部模糊与主页面完全对齐、搜索框阴影与关闭图标规范化、课程表紧凑 40dp 行高）

- **设置首页及全部子页（含法务页）顶部模糊与主页面完全一致**：
  - 统一传入 `topHeight = maxOf(safeTop + 80.dp, MainChromeMetrics.topBlurDp.dp)` 并先铺设 `.background(bg)` 再应用 `.spatialBlur(...)`，修复状态栏较高（如 iQOO 13 挖孔屏）时顶栏底部模糊提前截断以及透明边缘微暗问题；
  - 将设置页顶部遮罩由三停点 50% 实色替换为与主页面同源的 `mainHeaderBrush(80.dp)` 平滑渐变，并在状态栏实色保护区补齐 `blockChromeTouches()` 防止误触后方列表项。
- **设置页底部搜索框与右侧关闭圆钮规范化**：
  - 阴影与描边与全站顶栏悬浮圆钮 100% 对齐：浅色模式采用无边框纯白 `#FFFFFF` + `CampusElevation.Content (strength = 0.85f)` 极轻环境阴影，深色模式关闭阴影仅保留 `0.5dp` 6% 白高光细边；
  - 修复关闭圆钮展开/收起时 `graphicsLayer.alpha` 与阴影 `strength` 叠加导致的双重衰减及中缝阴影重叠问题；
  - 关闭圆钮图标固定为 `X` 形态（不再在收回动画过程中形变为放大镜），同时保留自然的缩放与淡入淡出过渡。
- **课程表紧凑单屏 40dp 行高**：
  - `AcademicTimetable` 基准行高由 `54dp` 压缩至 `40dp`（14 节总高约 `560dp`，表头同步收紧至 `42dp`），保留左侧 3 行节号与起止时间，继续保持课程块不透明盖线与完整显示课程名与上课地点。
- **验证状态**：本地与 CI 全量单元测试、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2` 与固定 V2+V3 签名校验通过；iQOO 13 真机观感、搜索框收放与覆盖升级待实测（未测试）。

---

# 1.3.3 / 97（对接 Campora 云端服务、QQ 账户云端同步与注销、应用内检查更新/公告及 `campora.cn` 官网源码归档）

- **Campora 云端服务接入（`https://api.campora.cn`）**：
  - 新增 `CamporaCloudApi.kt`（严格 HTTPS、短超时、零敏感日志），封装 QQ 云端验签同步（`POST /v1/auth/qq`）、会话退出（`POST /v1/auth/logout`）、云端账户永久注销（`DELETE /v1/me`）、应用版本检查（`GET /v1/app/version`）与全局公告（`GET /v1/notices`）。
- **QQ 账户本机优先 + 后台静默云端同步与注销**：
  - `QqAccountRepository` 扩展 Android Keystore AES-256-GCM 加密会话，兼容读取旧版 `1.3.2` 本机会话并自动后台同步至 `api.campora.cn`；若网络暂不可达仍保留本机正常登录并在下次前台自动重试；
  - `CampusAppAccountPage` 展示实时同步状态与云端账户 ID，支持待同步时手动「立即同步至云端」，并新增「注销云端账户」高危确认卡片；
  - 同步更新 `QQ_PRIVACY_SUMMARY` 及应用内 `privacy.html` / `terms.html` 如实披露云端存储字段与注销权利（学校身份与教务数据仍严格仅本机处理，绝不上传）。
- **版本更新检查与首页全局公告**：
  - 应用启动后台静默检查最新版本与活跃公告；「设置 › 关于」新增「检查更新」与「官方网站（`https://campora.cn`）」入口，发现新版本时展示徽标与更新日志卡片并支持一键跳转下载；若服务端声明强制更新且低于最低版本则弹窗提示；
  - 首页仅在存在活跃公告时展示可一键关闭的轻提示卡片，无公告时零占位。
- **`campora.cn` 官网与服务端部署源码归档**：
  - 新增 `website/`（Apple/ChatGPT 旗舰单页官网、自动深浅色 Campora 矢量图标、实时版本拉取、固定签名校验信息，以及与 App 逐字同步的 `/privacy`、`/terms`、`/licenses`、`.well-known/assetlinks.json`、`/campora/cas`）；
  - 新增无密钥的 `server/`（`main.py` 启用 `campora.cn` CORS 并更新至 `1.3.3/97`、`Caddyfile` 支持无扩展名洁净路径、`deploy.sh` 一键同步部署脚本）。
- **验证状态**：本地与 CI 全量单测（含新增 `CamporaCloudApiTest`）、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2` 与固定 V2+V3 签名校验通过；同步发布 GitHub Release `v1.3.3`；iQOO 13 真机 QQ 云端同步、注销、检查更新与覆盖升级待实测（未测试）。

---

# 1.3.2 / 96（品牌仓库迁至 `ChenDNDN/Campora`、学校/教务转场头部修复、课程表全显不透明色块、日常频道自定义与全站体验精修）

- **遗留 `campus-assistant` 标识与仓库链接统一更正**：
  - 将应用内帮助中心/反馈链接、GitHub 仓库地址与文档统一更新为 `https://github.com/ChenDNDN/Campora`；
  - 将 CAS 回调路径与占位主机更新为 `/campora/cas` 与 `campora.invalid`，TUST 设备指纹前缀更新为 `Campora:TUST:`，QQ 加密存储新增主 AAD `campora:qq:1906666851:v1` 并保留对旧 AAD 的无感兼容读取与平滑迁移。
- **「学校」↔「统一身份认证」↔「教务查询」头部静止固定与滚动位移修复**：
  - 「教务查询」页（含未认证引导态与已认证连接态）顶部统一展示 `SchoolIdentityHeader`（校徽 + 校名）；
  - 进入「统一身份认证」与「教务查询」时自动重置其历史滚动位置，且三页之间的静止校徽叠加层严格要求双方均处于列表顶端才启用，彻底消除离开/进入时若列表未置顶导致的校徽校名位移跳动。
- **课程表视觉与信息完整性升级**：
  - 课程块背景色改用不透明合成色（`compositeOver(cardFill)`）并提升层级（`zIndex(1f)`），完整盖住表格水平节次线；适当增高单节行高（`54dp` 基准）并取消课程名与上课地点的省略截断；
  - 去除课表底部大卡片提示，改为直接附在课表下方的精炼小字说明。
- **「关于」页旗舰卡片式重排版**：
  - 顶部居中展示随当前「应用图标」联动的 `88dp` 圆角图标 + 粗体 `Campora` 标题 + 版本号胶囊（`v1.3.2 (96)`）；中段改为左对齐 `27dp` 胶囊简介卡；底部承接 4 项功能入口胶囊与极简居中脚注。
- **深浅色一致性与交互反馈精修**：
  - 「切换学校」与「认证错误码说明」右侧 A–Z 首字母索引栏与水滴放大气泡移除硬编码绿色与固定灰，统一适配现有深浅色主色与浮层样式；
  - 「我的」页面「统一身份认证（已认证）」与「教务查询（已连接）」状态文字颜色统一为绿色；
  - 重制认证按钮加载动画为自定义圆角扫光旋转环 + 进度文字 + 成功描边打勾与触觉反馈（`CampusActionSpinnerButton`），并与「连接移动教务」按钮完全共用；
  - 统一深浅色模式下设置页底部搜索框与右侧圆形关闭按钮的底色、0.5dp 细描边与悬浮阴影（移除外层裁剪遮挡），消除浅色模式边缘不一致问题。
- **「日常」顶栏箭头渐显与频道排序/增减管理**：
  - 「日常」顶栏左侧返回箭头改为无背景圆形图标，随最左侧频道滑出连续淡入并在第二项滑至箭头右侧前完全显现，左侧边缘渐隐与模糊同步平移至箭头右侧；
  - 新增「日常」频道排序与增减功能（覆盖 `课程表 / 空教室 / 班车 / 作业 / 考试` 5 个频道，至少保留 1 个），支持「长按日常顶栏任意频道标签弹出管理面板」与「设置 › 常规 › 日常频道」双入口，持久化于本机 DataStore。
- **验证状态**：本地与 CI 全量单测（含新增 `DailyChannelPolicyTest`）、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2` 与固定 V2+V3 签名校验通过；iQOO 13 真机全项视觉、手势与覆盖升级待实测（未测试）。

---

# 1.3.1 / 95（学校 `.kt` 按英文缩写分包、北邮 CAS 单点会话持久化 + 校内免密网页查看器、教学云双轨课程/作业同步与提醒）

- **学校专属 `.kt` 文件按英文缩写标准分包**：
  - 建立 `cn.campora.app.school.bupt`（`school/bupt/`：`BuptCas`、`BuptTeachingCloud`、`BuptWebSessionBridge`、`BuptWebViewerPage`、`BuptUcloudClient`、`BuptUcloudRepository`、`MobileAcademic*`、`BusSchedule`、`BusWeekTable`）与 `cn.campora.app.school.tust`（`school/tust/`：`TustLogin`、`TustChallenge`、`TustRedirectPolicy`），单元测试目录同步镜像隔离。
- **北邮统一身份认证会话加密持久化与未来内嵌网页免密底座**：
  - `SchoolIdentityStore`（AndroidKeyStore AES-256-GCM）扩展加密保存北邮 `auth.bupt.edu.cn` 下发的 CAS SSO Cookie（如 `CASTGC`）、教学云会话（含 `user_id`）及可选的「保存统一认证密码」（默认关闭，仅本机加密，会话失效时可静默续期）；
  - 新增 `BuptWebSessionBridge`（同步有效 `auth.bupt.edu.cn` Cookie 至 `CookieManager`，退出认证或切换学校时一键彻底清空所有 Cookie、`WebStorage` 与加密缓存）与限定 `*.bupt.edu.cn` 的「北邮校内免密网页查看器」（`BuptWebViewerPage`），支持在 App 内免密直达北邮教学云作业页与官方校园通知页。
- **北邮教学云课程与关联作业双轨接入与提醒联动**：
  - 参照 `Yokumii/bupt-api-collected`（Apache-2.0）与 `byrdocs/bupt-auth`（MIT）协议实现 `BuptUcloudClient` 与 `BuptUcloudRepository`（`/ykt-site/site/list/student/current`、`/ykt-site/work/student/list`、`/ykt-site/work/detail`），按学号隔离使用 AndroidKeyStore 加密缓存于本机私有区，冷启动即刻展示并在后台静默刷新；通过 GitHub Actions Variables/Secrets（`CAMPUS_UCLOUD_CLIENT_ID` / `CAMPUS_UCLOUD_CLIENT_SECRET`）注入配置，源码零硬编码。
  - 升级北邮「作业」能力为统一身份认证后直接可用；「日常 › 作业」页支持按课程筛选 + 状态筛选 + 手动刷新 + 按需加载作业详情与附件 + 一键免密打开教学云作业页；同步接入首页「待完成作业」卡片与「通知 › 作业提醒（截止前 1 小时）」；北邮已认证页展示 CAS 会话状态、教学云同步摘要与可选保存密码开关。
- **验证状态**：本地与 CI 全量单测（含新增 `BuptUcloudAndSessionTest`）、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验、Release APK `aapt2` 与固定 V2+V3 签名校验通过；iQOO 13 真机北邮账号端到端登录、Cookie 免密查看教学云与覆盖升级待实测（未测试）。

---

# 1.3.0 / 94（全站 UI 旗舰级统一：27dp ChatGPT 大小胶囊、24dp 业务卡片体系、苹果日历风课程表与全站精修）

- **双圆角胶囊规范确立**：
  - **设置页与「我的」页**：恢复原版 ChatGPT **`27dp` 大小胶囊**体系（单行 `54dp / r=27dp` 完整药丸小胶囊；双行与多行分组 `70dp+ / r=27dp` 大胶囊）。
  - **「首页」与全站业务内容卡（`功能 / 成绩 / 考试 / 作业 / 空教室 / 班车 / 通知 / 校园地图 / 门控`）**：彻底淘汰旧版 `18dp` + `surfaceVariant` 灰底灰卡 `Panel`，统一升级为 **`24dp` 旗舰浮起卡片**（浅色 `#FFFFFF` 无边框、深色 `#1C1C1E` 配 `0.5dp` 6% 白高光细边）；全站筛选条、外链按钮与作业详情展开同步升级为 `CampusPillChip` 胶囊分段条与全圆角按钮，成绩页新增突出 GPA 汇总卡与右对齐分数排版，作业卡新增状态徽章胶囊。
- **「课程表」与「班车」苹果日历轻盈风重构**：
  - 课程表顶部升级为居中胶囊周次切换器 + 右侧「周 / 日」分段胶囊与「今天」圆角芯片；课表与班车时刻表均装入 `24dp` 浮起卡片，去掉厚重单元格竖边框改为极细水平节次引导线；课程块升级为 `10dp` 圆角柔和色调 + 左侧 `3dp` 色条，今日日期高亮为圆角药丸。
- **顶栏、首页、课程详情面板与弹窗全站一致化**：
  - **顶栏悬浮圆钮全站统一**：浅色全站统一纯白 `#FFFFFF` 悬浮圆钮配极轻环境阴影，深色统一 `#1C1C1E` 配 `0.5dp` 6% 白高光描边（扫一扫相机激活态保持深灰白字不变）。
  - **首页精修**：补齐「正在上课」实时进度条与柔和呼吸状态点（显示距下课剩余分钟）；「校园服务」4 格快捷入口增加 `44dp` 圆角轻底托图标容器。
  - **面板与弹窗统一**：「课程详情」底部面板改为自适应高度（不再硬截断 30%）并替换为 Campora 自研矢量图标（`location` / `account` / `clock`）；`MobileAcademicPage` 保存教务密码弹窗替换为 Campora 自定义大圆角卡片弹窗，消除原生 Material 3 `AlertDialog` 违和感。
- **设置页分组与间距节奏优化**：
  - 设置页卡片垂直间距由 `32dp` 收紧至 `18dp`；「常规」（触觉反馈 / 外观 / 标签栏 / 应用图标）与「学校」核心项（统一身份认证 / 教务查询 / 常用校区）各自合并为 `27dp` 大胶囊分组卡，「切换学校」保持独立小胶囊；全站设置项内部分割线统一为 `0.5dp` 水平缩进细线（带图标行对齐正文起点的 `56dp` 缩进）；「应用图标」页消除双层白卡套卡，两张图标卡直接并排浮于画布。
- **验证状态**：本地与 CI 全量单元测试、阻塞式 `lintDebug`、许可证扫描、SFCompose 资产校验与固定 V2+V3 签名校验通过；iQOO 13 真机全站视觉、课程表滑动、弹窗与覆盖升级待实测（未测试）。

---

# 1.2.36 / 93（自定义 `<glyph>` XML 资源、Apple/ChatGPT 级深浅色重构、学校页静止头部、原生模糊法务页与账户页重设计）

- **30 个 UI 控件图标留在 `APK/res/` 且禁止直接预览图像**：将全部 30 个自研 UI 控件图标从 `res/ui/drawable/` `<vector>` 转为标准 Android `res/ui/xml/ui_ic_*.xml` 自定义 `<glyph>` XML（非 `drawable/`、非 `<vector>` 根标签），重新注册 `src/main/res/ui` 并移除 `GenerateUiVectorsTask`；打包后作为真实 `R.xml.*` 留在 `APK/res/` 中（共 42 文件，可看 XML 但不可直接转化为图像预览），运行时由 `UiGlyphLoader.kt` 解析并缓存为原生 Compose `ImageVector`。
- **经典标签栏选中加深颜色更柔和**：`lightSelected` 调轻至 `#E5E5EC`（浅色 `#F2F2F7` 画布上柔和轻托）、`darkSelected` 调轻至 `#1E1E21`（纯黑 OLED `#000000` 上微浮起质感），保持点击即时同步高亮不变。
- **「学校」页与「统一身份认证」页转场头部静止固定**：当已选学校且在「学校」↔「统一身份认证」间转场时，顶部 `SchoolIdentityHeader`（校徽与校名）固定在转场叠加层上方静止不动，底部列表与按钮按对称淡入淡出平滑切换。
- **旗舰级深浅色配色重构（Apple iOS + ChatGPT 风格）**：
  - 浅色模式升级为 `#F2F2F7` iOS Grouped 画布 + **无边框纯白 `#FFFFFF` 浮起卡片** + 7% 黑色 `0.5dp` 极细内部分割线；
  - 深色模式升级为 **纯黑 OLED `#000000`** 画布 + `#1C1C1E` 卡片配合 `0.5dp` 6% 白色高光描边 + `#262629` 浮层 + `#2C2C2E` 控件 + 9% 白色内部分割线；
  - 同步统一清理 `CampusHome.kt`（原硬编码 `#F4F4F5`/`#1F1F1F`）、`MainActivity.kt`、`SettingsCapsule.kt` 与 `res/theme/values/theme_colors.xml` 全部 30 项色板令牌。
- **使用条款、隐私政策、开源许可内容更新 + 原生顶部渐进模糊**：更新 `assets/legal/{terms,privacy,licenses}.html` 至 `2026 年 12 月 15 日`（完整涵盖应用图标切换、Liquid Glass/经典主题、R8 资源裁剪与当前 SDK 依赖），并将 `LegalWebPage.kt` 从 `WebView` 重构为 **100% 原生 Jetpack Compose `LazyColumn` 阅读器**（基于 Jsoup 解析 HTML、支持可展开 `<details>` 许可卡片与 HTTPS 外链），统一接入与设置页相同的顶部 `.spatialBlur(1f, top = true, bottomEnabled = false)` 原生渐进模糊效果。
- **账户页面重设计**：重构 `CampusAppAccountPage.kt`，采用顶部 84dp 圆形居中头像 + 登录状态徽章胶囊、腾讯品牌蓝 `#12B7F5` 主按钮 `使用 QQ 登录`、卡片化账号信息 / 账号管理 / 隐私与条款分组，以及底部克制红字卡片化 `退出登录`，彻底清除零散悬浮文字按钮。
- **验证状态**：本地与 CI 全量单元测试、阻塞式 `lintDebug`、Release APK `aapt2` 42 文件（30 `xml/` + 12 系统文件，0 UI `drawable/`）审计与固定 V2+V3 签名校验通过；iQOO 13 真机观感、静止头部转场、原生法务阅读器顶部模糊与覆盖升级待实测（未测试）。

---

# 1.2.35 / 92（`res/ui` 编译期归位、返回动画一致化、经典底栏即时高亮与页面排版精修）

- **30 个 UI 控件 XML 归位源码 `res/ui/drawable/` 且禁止 APK 预览**：将 30 个控件 XML 移回 `app/src/main/res/ui/drawable/` 统一管理，但不注册至 Gradle `res.directories`，继续由 `GenerateUiVectorsTask` 编译期生成 `CamporaUiVectors` 编入 DEX，确保打包后的 APK `res/` 仅保留 12 个系统必需文件（0 个可预览控件 XML）。
- **按钮返回与系统返回手势动画完全一致（含扫一扫）**：普通页面/设置页交接点调整为 50% / 50% 严格对称（淡出与淡入同样平稳），点击返回按钮与系统返回手势收尾统一使用同一套正向临界阻尼物理弹簧；扫一扫页面淡入淡出放慢至舒缓的 320ms `FastOutSlowIn`，且手势松手收尾统一按剩余比例走同一 320ms 淡出曲线。
- **经典标签栏高亮即时同步**：移除 `BottomNavigation.kt` 中选中胶囊的 150ms 淡入动画，使高亮背景与图标变色/填充在同一帧同步达到最亮。
- **浅色模式背景与卡片区分度增强**：浅色画布由 `#F5F5F7` 调整为经典 iOS Grouped `#EFEFF4`（次级控件 `#E3E3E8`、选中 `#DADAE0`、细边框 `#DFDFE5`），与纯白卡片 `#FFFFFF` 拉开清晰层次；同步更新 `theme_colors.xml`。
- **「学校」与「关于」页面排版整合**：「学校」页顶部改用与「统一身份认证」页一致的居中垂直 `SchoolIdentityHeader`（82dp 圆形校徽 + 居中 26sp 校名）；「关于」页直接将原「Campora Android 版」品牌信息、版本号、标语与简介整合至上方（82dp 图标紧凑一屏），下方排列 4 项功能按钮卡片并移除冗余二级子页。
- **验证状态**：本地与 CI 全量单测、阻塞式 `lintDebug`、APK `res/` 12 文件审计与固定签名校验通过；iQOO 13 真机手势动画、浅色对比度及页面观感待实测。

---

# 1.2.34 / 91（30 个 UI 控件图标迁出 APK `res/` 改为编译期代码生成）

- **编译期 UI 矢量生成（隐藏 APK `res/` 控件 XML 预览）**：将 30 个应用自研 UI 控件图标（`ui_ic_tab_*` 4、`ui_ic_scan_*` 4、`ui_ic_settings_*` 22）从 `app/src/main/res/ui/drawable/` 迁至不参与 Android `res` 打包的 `app/src/main/icons/ui/`，通过 `app/build.gradle.kts` 内置缓存任务 `GenerateUiVectorsTask` 在编译期自动生成 `CamporaUiVectors.kt`（原生 Compose `ImageVector.Builder` 字节码）。
- **源码便利与 APK 保护兼得**：源码中依旧按单文件标准 `<vector>` XML 管理、可直接在 IDE 预览修改；打包后的 Release APK `res/` 彻底清除全部 30 个 UI 控件 XML，仅剩 12 个 Android 系统/校徽/FileProvider 必需文件，且继续执行 AAPT2 路径缩短、资源名折叠混淆与 16KB 对齐。
- **验证状态**：本地与 CI 单元测试验证 6 域 `res/`（禁止 `ui` 域）、30 个 `icons/ui/` XML 与生成后的 `CamporaUiVectors` 实例化；真机 UI 与覆盖安装待 iQOO 13 实测。

---

# 1.2.33 / 90（高阶中性深浅色阶与 Liquid Glass 悬浮岛精修）

- **深浅色画布与表面层级重构**：
  - 浅色模式升级为 `#F5F5F7` 微灰画布 + `#FFFFFF` 纯白浮起卡片（`lightPanel` 与 `lightCard` 统一纯白，`lightControl` `#EBEBF0`、`lightSelected` `#E5E5EA`、`lightInk` `#1C1C1E`、`lightMuted` `#6E6E73`、`lightOutline` `#E5E5EA`），彻底消除纯白底纯白卡的扁平感；
  - 深色模式升级为 `#0E0E10` OLED 极深碳黑画布 + 清晰阶梯灰卡（`darkCard` `#1C1C1E`、`darkPopup` `#262628`、`darkControl` `#2C2C2E`、`darkSelected` `#3A3A3C`、`darkInk` `#F5F5F7`、`darkMuted` `#98989D`），提升 OLED 对比度与玻璃高光通透感；
  - `res/theme/values/theme_colors.xml` 与 `CampusPalette.kt` 同步更新并由单测验证 30 项令牌 1:1 一致及 WCAG AA 对比度。
- **Liquid Glass 标签栏悬浮岛调校**：两侧水平留白收紧至 `24dp`、底部 `10dp`、最大宽度上限 `368dp`，呈现轻盈悬浮岛比例；扩散量微调至 `0.18f`（保留清澈折射与高光，同时提升密集文字滚过时的可读性）；保留系统清澈蓝（浅 `#007AFF` / 深 `#0A84FF`）作为透镜专属点睛色，未修改 `third_party/glasmio` 固定子模块。
- **Release 资源名折叠混淆**：在保留 AGP 默认 AAPT2 路径缩短（保留 `.xml`/`.png` 扩展名确保系统解析）基础上，于签名阶段前新增 `aapt2 optimize --collapse-resource-names --deduplicate-entry-values` 与 `zipalign -P 16 -f 4`（16KB 页对齐），将 `resources.arsc` 内全部资源名折叠为 `0_resource_name_obfuscated`，提高解包与直接复用图标资源的门槛。
- **验证状态**：本地与 CI 单元测试及 Lint 覆盖色阶、对比度与扩散参数；iQOO 13 深浅色观感与真机覆盖升级待实测。

---

# 1.2.32 / 89（资源架构 7 域单一真源与 Release 冗余资源裁剪）

- **7 域资源架构与单一数据源**：`app/src/main/res/` 扩展为 `brand`、`launcher`、`notification`、`school`、`ui`、`theme`、`system` 7 域并严格绑定文件前缀；品牌 512×512 路径唯一抽入 `brand_paths.xml`，`ic_stat_campora.xml` 通过 `<group translateX/Y="128">` 直接复用同一路径；应用名、图标名与通知渠道文案收归各域 `*_strings.xml`；`theme_colors.xml` 与 `1.2.31` `CampusPalette` 30 项色板令牌强校验一致。
- **30 个静态 UI 矢量图标迁入 `res/ui/drawable/`**：将原手写在 Kotlin 中的 `SettingsGlyphs`（22）、`ClassicTabVectors`（4）、`ScannerGlyphs` 与 `scanGlyph`（4）全部导出为标准 `ui_ic_*.xml` 矢量资源并通过 `vectorResource` 加载，保留现有视觉几何与 Clear Liquid Glass 底栏表现。
- **`assets/` 同步按域归类**：北邮高清地图与参考数据整理至 `assets/school/bupt/`（`campus_reference.json`、`map_shahe.png`、`map_xitucheng.jpg`），法务页面保留在 `assets/legal/`。
- **Release 无混淆仅裁剪瘦身**：保留 AGP 默认 AAPT2 路径缩短优化；开启 `isMinifyEnabled = true`、`isShrinkResources = true` 配合无混淆/无字节码改写规则（`app/proguard-rules.pro`）与 `res/system/raw/system_keep.xml`，并移除未使用的 ZXing `CaptureActivity`，剔除 Glasmio 贴纸（2.21 MB+）等 55+ 个第三方冗余资源。
- **测试与验证**：`AppIconTest`、`CampusPaletteTest`、`DailyServicesTest` 覆盖 7 域结构、单一路径真源、30 项色板一致性与 `assets/school/bupt/`；真机 UI 视觉、扫码、QQ 登录与覆盖升级仍待 iQOO 13 实测。

---

# 1.2.31 / 88（恢复 1.2.29 的标签栏）

- 恢复 1.2.29 的 Liquid Glass 玻璃材质、背景采样、选中透镜和交互，保留蓝色选中图文与原有深浅配色。
- 移除 1.2.30 的光学补丁和构建副本，重新直接构建固定的 Glasmio 0.1.6 子模块。
- 签名配置与数据格式不变。提交、测试与构建结果见 [#57](https://github.com/ChenDNDN/campora/issues/57)。覆盖安装与视觉对照尚待真机验证。

---

# 1.2.30 / 87（清晰的 Liquid Glass 底栏）

- 底栏显式选择 Clear 材质，关闭主模糊和填充模糊。背景采样改为原分辨率。选中透镜不再额外柔化，保留选中底色、蓝色图文、边缘高光与横拖回弹。
- 构建时在 Glasmio 0.1.6 的独立副本上应用局部补丁。经典模式和未启用选项的控件不变。
- 新增光学参数测试。提交与实际构建结果见 [#55](https://github.com/ChenDNDN/campora/issues/55)。iQOO 13 上的视觉、帧时间和覆盖安装待验收。

---

# 1.2.29 / 86（Liquid Glass Clear）

- 浅色和深色标签栏的扩散量由 0.20 和 0.50 统一调至 Clear（0.00）。保留页面采样、按压和拖动透镜、选中底色与蓝色前景。经典模式不变。
- 更新扩散量回归测试。提交和构建结果见 [#53](https://github.com/ChenDNDN/campora/issues/53)。真机观感待验证。

---

# 1.2.28 / 85（Liquid Glass 标签栏）

- 按参考图移除底部渐进模糊和旧系统渐隐遮罩，保留胶囊内部的背景采样、折射和拖动透镜。
- 两种模式均用蓝色标记选中项。浅色采用更通透的玻璃和黑色未选内容，深色采用深灰玻璃和白色未选内容。滚动不再改变标签配色。
- 侧边间距由 16dp 调至 12dp。经典标签栏、日常页顶部标签、全局配色和四个入口不变。
- 更新材质与配色单测。实际提交及构建结果见 [#51](https://github.com/ChenDNDN/campora/issues/51)，真机对照待验收。

---

# 1.2.27 / 84（Liquid Glass 标签栏）

- 删除“减少透明度”开关、搜索词及应用状态。首次读取设置时移除旧键，保留标签栏样式和其他偏好。
- 玻璃、图标与文字共享背景明暗变化。减轻表面填充，滚动到标签栏下方的内容逐渐柔化。横屏与宽屏限制胶囊宽度，避让挖孔。
- 保留经典标签栏、四个页面栈与全局动画设置。新增迁移与中性颜色测试。
- [任务 #49](https://github.com/ChenDNDN/campora/issues/49) 跟踪提交及构建结果。iQOO 13 真机效果与覆盖安装待验证。

---

# 1.2.26 / 83（中性极简配色）

## 调整
- 撤销 1.2.25 新增的翡翠绿品牌强调色，以及象牙白 / 绿灰色调；恢复白色、浅灰与石墨灰组成的中性界面。
- Material 3 主色、导航选中状态、开关和主要操作按钮回归黑白灰，不引入北邮蓝；原始品牌图标资源与校徽、第三方服务品牌色保持不变。
- 保留 Glasmio 0.1.6 原生 Regular 材质、背景采样、折射、Control Lens、弹簧动画与自适应明暗。
- 保留持久化「减少透明度」设置、既有页面布局、导航尺寸与页面转场。

## 验证
- 自动化 CI 与固定签名 Release 构建：待 PR 检查。
- iQOO 13 / OriginOS 深浅色及 Liquid Glass 真机验收：待测试。

---

# 1.2.25 / 82（历史版本）

## 新增与调整
- 全局 UI 语义色升级为「翡翠绿 + 石墨灰 + 象牙白」：浅色采用温润象牙白底色与白色卡片，深色保留石墨灰层级并增加克制的绿灰倾向。
- Material 3 primary / secondary / tertiary 语义色统一为 Campora 翡翠品牌色；选中导航、开关、进度、学校认证与确认操作使用克制的品牌强调色。
- Liquid Glass 基于固定 Glasmio 0.1.6：使用默认 Regular 扩散配方（0.5），启用自适应内容明暗；仅设置 selected-content accent，不给玻璃表面染色。
- 保留 Glasmio 原生玻璃背景采样、折射、Control Lens、边缘光学表现和弹簧动画；不改导航尺寸、页面布局、Classic 标签栏或页面转场。
- 新增持久化「减少透明度」设置，默认关闭，仅在 Liquid Glass 模式显示。
- 保留品牌图标资源中的既有颜色，UI 主题色与图标色分别管理。

## 验证
- 自动化 CI 与 Release 构建：待 PR 检查。
- iQOO 13 / OriginOS 真机视觉与性能：待测试，不以 CI 代替。

---

# 1.2.24 (versionCode 81)

- 统一原生状态栏、通知中心、桌面图标与 APK 图标四处视觉占比：`<application android:icon / roundIcon>` 恢复与 `.LauncherDark` 共用同一套 `@mipmap/ic_launcher`（`<adaptive-icon>`），确保 APK 安装包与默认桌面图标 1:1 同源同大；新增原生通知专用 `24dp` 纯白透明底矢量 `ic_stat_campora.xml`（`768×768` 视口，将 `512` 品牌路径精确平移 `+128` 居于 `(384, 384)`，四边留白 `16.6667%`，标志占画布比与 `108dp` Adaptive Icon 全画布 1:1 相等，零误差 180° 中心对称），`ReminderEngine` 切换至 `R.drawable.ic_stat_campora`。原 `brand_mark_mono`（原 `campora_mark`）继续供桌面 `<monochrome>`、关于页与菜单使用，暂不改动 `VivoReminder` 厂商原子通知槽位。
- 优化 `app/src/main/res/` 资源存储规则：通过 Gradle `sourceSets.named("main").res.setSrcDirs(...)` 将资源按职责拆分为 `brand/`、`launcher/`、`notification/`、`school/`、`theme/`、`system/` 6 个域目录，统一 `brand_*` / `launcher_*` / `ic_launcher*` / `ic_stat_*` / `school_*` 命名前缀，品牌色值集中抽离至 `res/brand/values/brand_colors.xml`，新增规范文档 `docs/RESOURCES.md` 与 `AppIconTest` 目录/前缀/对称自动化门禁。
- 真机状态栏、通知中心、桌面与 APK 安装器实测及覆盖升级待设备验收。

# 1.2.23 (versionCode 80)

- OriginOS 真机的状态栏和通知中心都显示彩色图标。应用级普通及圆形图标直接使用原始深色矢量，SuperX 根据当前桌面样式使用深浅色原图。桌面别名保留自适应图层，标准小图标保留透明底同路径轮廓。系统应用信息等读取包图标的位置也可能变化。
- 两份彩色矢量只调整固有尺寸为 48dp，保持 512 × 512 画布、路径和留白。新增资源绑定和固有尺寸断言。提交、CI、真机复测见 [#42](https://github.com/ChenDNDN/campora/issues/42)。

# 1.2.22 (versionCode 79)

- 按深浅色桌面图标统一标志比例。APK 和圆形入口复用现有桌面图标，通知、菜单、关于页与主题图标共用单色矢量。应用图标资源由 19 个文件精简为 8 个。
- 已静态核对资源引用。AppIconTest 覆盖图案路径、内缩与入口复用。构建及签名结果见 [#42](https://github.com/ChenDNDN/campora/issues/42)。OriginOS 显示和覆盖安装待真机确认。

# 1.2.21 (versionCode 78)

- 通知标题与状态栏的单色标志居中缩至 1.2.20 的 80%。应用级彩色图标另用独立资源，按相同比例缩小标志，系统应用信息等位置也可能使用它。桌面两个别名、设置预览与 SuperX 保持原样。
- AppIconTest 校验图案路径、留白、填色以及应用级和桌面图标的分离。构建和签名结果见 [#42](https://github.com/ChenDNDN/campora/issues/42)。OriginOS 取图方式、外框和实机显示待确认。

# 1.2.20 (versionCode 77)

- 通知中心与状态栏使用透明底 Campora 单色标志，复用深浅色品牌图的两条路径，去掉旧学士帽。vivo / iQOO SuperX 在生成课程通知时读取已启用的深浅色桌面图标。升级时刷新仍在通知栏的有效提醒，保留已划掉提醒的去重记录。
- 新增通知轮廓与深浅色映射测试。构建及签名结果见 [#41](https://github.com/ChenDNDN/campora/issues/41)。iQOO 13 实机效果、原子通知准入与覆盖安装待验证。

# 1.2.19 (versionCode 76)

- 深色、浅色桌面图标沿用 Campus Assistant 1.2.15（`2c33ce7`）的 `16.6667%` 四边内缩，复用 Campora 原有矢量预览图。普通与圆形入口共用对应前景。系统主题单色图标恢复原版 mdpi 至 xxxhdpi 五档资源。设置预览、包名与签名配置不变。
- 已比对 1.2.13 和 1.2.15 的图标引用与前景资源。构建与签名结果见 [#40](https://github.com/ChenDNDN/campora/issues/40)，iQOO 13 桌面显示与覆盖安装待真机验证。

# 1.2.18 (versionCode 75)

- 桌面 Adaptive Icon 深色、浅色与单色前景恢复为所有者提供的 `campus-assistant-brand.zip` 原版 Android 资源参数：`translateX/Y=8.176`、`scaleX/Y=0.179`；与原始 `mipmap-xxxhdpi/ic_launcher_foreground.png` 的 432×432 资源及 232×212 可见范围一致。设置页预览不作缩放修改。
- 版本升级至 1.2.18 / versionCode 75；包名、固定签名与其他功能保持不变。

# 1.2.16 (versionCode 73)

- Campora 身份彻底统一：Android `applicationId`、Gradle `namespace`、全部 Kotlin 源码与测试包均为 `cn.campora.app`，所有 Kotlin 文件迁移至 `cn/campora/app` 目录；工程名、桌面显示名、关于页和法律文案同步更名。
- 接入所有者提供的 Campora 原版图标：深浅色 Adaptive Icon、单色图层、设置页预览均采用原始矢量路径与配色；保留现有深浅色图标切换机制。
- 未来 iOS Bundle ID 规划为 `cn.campora.app`；HarmonyOS `bundleName` 暂定 `cn.campora.harmony`。两个平台工程尚未建立。
- 备份导出与导入均严格限定 `app=cn.campora.app`（schemaVersion 1）；拒绝其他应用标识，不提供旧应用备份兼容。
- Release 固定 V2 + V3（V1/V4 关闭）；CI 验证四种 scheme，并校验新证书 SHA-256 与 QQ MD5。新证书指纹已登记在 `docs/SIGNING.md`。
- **发布阻塞**：所有者仍需更新 GitHub Actions 六项签名 Secrets 和 QQ 互联控制台中的 Android 包名/MD5；完成前不合并 main、不触发正式签名 APK。PR CI #164 的单测、Lint、Debug APK、SFCompose 资源校验均已通过；正式 Release 按 PR 规则跳过，iQOO 13 真机验收待进行。

# 1.2.15 (versionCode 72)

- 普通页面恢复严格镜像的进退转场：保留 5% 位移、400/1.0 弹簧轨迹与统一 CampusMotionController；进入在 42% 内容交接，退出在 58% 交接，正常完整退出按同一时间曲线反向采样。预测返回与按钮返回使用相同位移和透明度规则，取消或中断仍使用原弹簧续接。
- 扫一扫恢复 220ms 原地覆盖式淡入淡出，不移动、不缩放、不使用正文依序淡化；过渡期间实际底页保持静止且不透明，底栏与底页同步保留。手势返回沿用相同覆盖曲线。
- 保留首页、设置右上角卡片先完整收回再导航的机制、固定顶栏及两种主题；新增 101 个进度采样点的双向镜像、扫码底页不透明与零位移回归。签名、应用 ID 不变。CI 与实机验收见 [Issue #33](https://github.com/ChenDNDN/campus-assistant/issues/33)。

# 1.2.14 (versionCode 71)

- Campus Motion 2.1（方案 B）：普通页面位移 5%，全局唯一 CampusMotionController 保留 400/1.0 弹簧；42% 进度交接的 fade-through 令新旧内容透明度互斥，背景及顶部按钮稳定。设置覆盖层和扫码也按共享进度依序淡化，扫码普通进退保留 220ms、无横向位移。真实预测返回为不透明双页，当前页跟手滑离、取消复位，避免透出重叠文字。
- 首页快捷卡片和设置应用菜单共用 CampusOverflowSelection；选中项目后播放完整收回动画，实际关闭且经过一帧后仅执行一次目标导航或外部链接；返回创建闭合菜单状态，失效访问丢弃待执行动作。首页加减号共用卡片收回进度；普通点外部关闭不触发导航。
- 新增全进度透明度互斥、不透明预测返回、关闭后单次导航及陈旧动作取消测试。固定包名、签名、两种主题、模糊缓存及独立主标签栈保留。最新 CI、签名及真机结果以 [Issue #31](https://github.com/ChenDNDN/campus-assistant/issues/31) 为准。

# 1.2.13 (versionCode 70)

- Campus Motion 2.0：全局 CampusMotionController 以单个 Animatable 驱动正文双页、固定顶栏形变/透明度、底栏显隐及设置/扫码覆盖层。10% 位移、刚度 400、阻尼 1.0；四个主标签保留独立栈并直接切换，扫码普通进出仍为淡入淡出。
- 快捷卡片点击扫一扫/设置时立即销毁旧的过渡状态及图标动画，回首页不继续旧收起动画。
- 缓存空间模糊 RenderEffect；详情、设置层级及扫码使用真实上一目的页的双层预览；手势进度 0–1，松开继承估计速度并提交导航，取消同步复位。加入本地 debug JankStats 与可选 Macrobenchmark/Perfetto 真机测量配置。
- CI、正式签名与实机动画/性能结果见 [Issue #29](https://github.com/ChenDNDN/campus-assistant/issues/29)。尚无真机性能数据。

# 1.2.12 (versionCode 69)

- 顶部左右按钮独立于正文转场，固定屏幕位置；共同槽位图标采用原生连续 Bézier 形变，同图标不变，新增/消失按钮分别淡入/淡出，失效按钮不拦截触控。
- 覆盖主页、业务详情、设置及其子页、扫码；正文保持 15% 位移与 130/190ms 时序，侧推栏仍按原手势移动。保留 Glasmio 与深浅色配色。
- 新增槽位映射与几何拓扑回归测试。CI、签名、真机验收见 [Issue #27](https://github.com/ChenDNDN/campus-assistant/issues/27)。

# 1.2.11 (versionCode 68)

- 新增 Campus Morph 原生固定配对形变：侧栏菜单与关闭、快捷加减号、设置搜索关闭、选项展开/折叠。基于同拓扑三次 Bézier 插值及 Compose 弹簧；手势/IME 共用原进度。未引入 Morphicons JS 或修改 Glasmio 底栏透镜。

- 深色 Liquid Glass 底栏透镜 accent 提亮为 #FFFFFF，未选中仍为 #A8A8A8；浅色、经典及日常子标签保持原色。保留透镜采样与动画。
- 新增配色隔离回归测试。CI、正式签名与真机验收见 [Issue #25](https://github.com/ChenDNDN/campus-assistant/issues/25)。

# 1.2.10 (versionCode 67)

- 按所有者批准的方案 A 统一石墨灰深色主题，页面 #181818、卡片 #242424、悬浮控件 #303030、选中 #3A3A3A、浮层 #2C2C2C。
- 同步设置、首页、课程详情、系统窗口、法律文档及文字与分隔线；深色侧栏遮罩从 20% 降为 12%，保留布局、动效、触控及 Glasmio 采样。
- 浅色页面配色不变，启动窗口预览背景与浅色页面一致。CI 和真机结果见 [Issue #23](https://github.com/ChenDNDN/campus-assistant/issues/23)。

# 1.2.9 (versionCode 66)

- 课程表、首页课程和通知共用 30% 窗口高度的底部详情。保留当前页面，按课程颜色标识，展示上课时间、地点、教师、节次、周次与来源。长内容可滚动。
- 设置中的通知排在权限管理前。「更多」标签及关联标题、备份提示改为「功能」，保持原导航标识。
- 新增周次压缩、节次和标签回归测试。提交、实际验证、CI 与签名交付记录见 [#21 关联 PR](https://github.com/ChenDNDN/campus-assistant/issues/21)。

# 1.2.8 (versionCode 65)

根据 1.2.7 实机反馈将普通页面和设置页的横向位移修正为屏宽的 15%，保留先淡出后淡入、主标签直接切换和独立扫码过渡。通知页复用设置页的分组、开关、时间选择菜单和深浅色样式。提交、CI、签名与覆盖验证见 [PR #20](https://github.com/ChenDNDN/campus-assistant/pull/20)。

# 1.2.7 (versionCode 64)

- 进入详情时原页向左偏移屏宽的 85% 并淡出，新页从右侧 85% 处淡入。返回方向相反。主标签直接切换，保留各栈测量结果。日常页课程表标签滑出后可一键把标签栏滚回起点。
- 断开移动教务、退出认证沿用退出登录按钮，统一警告红和 QQ 蓝。扫码支持多结果、反色及多种二维和一维码，本机识别，手动选择操作。
- 设置新增「通知」。课程支持课前倒计时、上课进度、短课间切换与结束撤回。优先向 vivo / iQOO 请求原子通知，保留系统通知。考试、作业、班车可单独开启。
- [Issue #17](https://github.com/ChenDNDN/campus-assistant/issues/17) · [PR #18](https://github.com/ChenDNDN/campus-assistant/pull/18)。实现 `7e07e9c` 的[首轮 CI](https://github.com/ChenDNDN/campus-assistant/actions/runs/49090510850)通过单测、Lint、Debug 构建。追加课间重载、夜间调度及反色测试。[第二轮 CI](https://github.com/ChenDNDN/campus-assistant/actions/runs/49091230328) 发现低对比度反色样例漏读，后续增加灰度拉伸与反色全局阈值路径。最终签名构建与模拟器记录见 PR。OriginOS 真机未验证。

# 1.2.6 (versionCode 63)

- 底部标签栏切换只淡出、淡入正文，左右按钮留在原位。详情和设置保留滑动转场。顶部圆形控件和扫码返回共用 48 dp 裁剪和按压范围。
- 课表参考归档 BUPTAssistant 的 14 节网格，固定节次与起止时间，当前时钟显示在当天红线上方，周切换与日视图开关合为一行。字母索引改为带尖端的圆形气泡。
- 按[后勤部原通知](https://hq.bupt.edu.cn/info/1010/1541.htm)显示两个时段、两个方向的七天班次矩阵。默认显示 9 月 7 日起常规表。数据为离线通知，临时调度以学校公告为准。
- 实现提交 `62011dd`，本地 SFCompose 扫描通过。新增班次全表与节次指针测试，CI 和验收见 [Issue #15 关联 PR](https://github.com/ChenDNDN/campus-assistant/issues/15)。真机未测试。

# 1.2.5 (versionCode 62)

- 修复扫码预览持续低于约 9 帧/秒时黑色遮罩可能一直不消失的问题。普通相机仍可在 6 个不同帧且至少 150 ms 后开始显示。低帧率时检查至少 6 帧、跨度至少 500 ms、间隔不超过 500 ms。仅在预览和纹理持续可用且一直没有有效时间戳时，1.5 秒后交由相机直接显示。
- [1.2.4 正式构建 #121](https://github.com/ChenDNDN/campus-assistant/actions/runs/49067892283) 签名、校验通过。API 37 模拟器从 1.2.3 升级后保留学校与校区，已验证菜单开合、地图原图双击缩放和平移、周五与周日班车、设置返回，复现扫码低帧率黑屏。
- 修复提交 `5e82fe2`，新增四项回归测试。1.2.5 结果跟踪 [Issue #13](https://github.com/ChenDNDN/campus-assistant/issues/13) 与 [Actions](https://github.com/ChenDNDN/campus-assistant/actions/workflows/build-apk.yml)。未进行真机测试。

# 1.2.4 (versionCode 61)

- 页面顶栏随内容一起滑动。旧页先左移淡出，新页再从右侧淡入，返回方向相反。扫一扫保留独立过渡。
- 首页移除今日课程列表，保留下一节课摘要。主菜单与设置页共用按钮下方锚点，展开时加号变减号。
- 课表每分钟高度由 1.08 dp 调整为 0.84 dp，红线限定在当天列。日常标签边缘用透明蒙版和较柔和的模糊过渡。
- 对照后勤部原通知整理两校区班车的时刻、车数、发车地点及假期提醒。地图缩略图不接管缩放，灯箱支持原图区域解码、双击、捏合和平移。
- 相机预览门槛由 12 帧且至少 330 ms 调整为 6 帧且至少 150 ms，帧间隔超过 110 ms 会重新计数。遮罩淡出由 300 ms 调整为 150 ms。
- 代码 `6702cf2` 的 [PR 构建 #119](https://github.com/ChenDNDN/campus-assistant/actions/runs/49067041876) 已通过单元测试、Lint、Debug 编译和资源检查。后续大图分块调整及正式签名结果见 [PR #12](https://github.com/ChenDNDN/campus-assistant/pull/12) 和 [main 构建](https://github.com/ChenDNDN/campus-assistant/actions/workflows/build-apk.yml?query=branch%3Amain)。相机耗时、帧率、交互及覆盖安装未实测。

# 1.2.3 (versionCode 60)

- Limit main chrome pointer guards to fully opaque regions (classic bottom 62dp plus system inset; top status inset plus 10dp). Visible transitional blur remains interactive; top header solid gradient stop matches guard.
- Restore the Daily pager's full-height sampled viewport with initial lazy-list content padding, so vertical scrolling passes behind the top blur. Keep horizontal tab edge blur.
- Daily text center aligns with the two 48dp button centers, independently of the underline; reduce underline gap from half to one-quarter of the font size, retain 85% width.
- Change the shared main floating overflow trigger from ellipsis to plus and retain only Scan and Settings, removing Learning, Campus Life and Personal Center from this card only.
- 1.2.2 Build #117 succeeded. New build and physical gesture/layout checks pending.

# 1.2.2 (versionCode 59)

- Reduce the push drawer scrim from 52% gray to 20% black, retaining the 80% panel geometry and all gestures.
- Classic bottom navigation: every tab owns its full 62dp equal-width touch slot; the existing 48dp pill remains unchanged. Explicit input guards cover the complete top and classic bottom regional blur areas; bottom guard follows IME padding. Increase scroll clearance so content is not trapped underneath.
- Place the 日常 text tab strip inside the top floating header, between its two unchanged 48dp buttons; share one pager state between the header and page body.
- Rename the second main tab to 日常 in both styles. Use a five-page, horizontally swipeable pager: 课程表 / 空教室 / 班车 / 作业 / 考试. Entering or reselecting the main tab defaults to 课程表; returning from a detail page restores the actual pager state. Selected underline follows measured text width (85%) with a half-font-height gap. Horizontal scrolling, selected-tab reveal, edge optical blur on API 33+ and fading fallback; share classic/Glass tab colors.
- All internal business links open independent full-screen destinations with rightward enter/reverse transition and back-only header, no main tab bar. Distinguish timetable/service-detail links from tab roots; preserve route permission checks, archive isolation and caller history. External links and existing management/scanner flows keep their own behavior.
- Add navigation, capability and geometry regression assertions. 1.2.1 CI #114 succeeded; new CI and physical touch/swipe validation pending. Fixed signing/dependencies unchanged.

# 1.2.1 (versionCode 58)

- Add a humorous, non-interactive centered message to the existing push drawer, without changing its geometry, gestures or navigation.
- About: use Version X.X.X in the menu and detail page, remove detail background capsule, center the existing brand mark, name, version and revised description.
- Refresh local Terms, Privacy Policy and Open Source Licenses for the current school-scoped architecture. Keep original license texts and attribution, render all legal footers from BuildConfig, and document unresolved release compliance checks.
- 1.2.0 Build #113 succeeded. No new dependencies, fixed signing unchanged. 1.2.1 CI/device verification pending.

# 1.2.0 (versionCode 57)

- Establish the SchoolProvider capability layer, unified CampusBusinessContext and business access policy for guest, BUPT and TUST; keep QQ independent of school identity.
- Adapt Home G, More, My and all business routes to school capabilities and authentication state, including startup restoration.
- Separate live academic data from imported offline backup archives; restrict live data to the matching school/account and classroom campus. Legacy records remain available through explicit offline viewing. Update privacy documentation.
- Centralize navigation decisions and invalidate old school/account detail stacks. Merge the school deselection fix: return directly to Home instead of reopening school selection.
- Add business context, route guard, account isolation, archive and navigation regression tests. Preserve fixed signing, existing foreground refresh and both tab-bar styles.
- Room persistence, per-resource sync scheduling and additional TUST services remain future phases. CI and real-device acceptance pending.

# 1.1.10 (versionCode 56)

- Implement the approved Campus Assistant dashboard G: date/week and greeting, live-derived featured lesson/countdown, assignment/exam metric cards, chronological lesson list, campus service shortcuts and labeled historical notices. No fabricated records; unknown counts use a dash. Respect school scope on the home page and use existing business routes.
- Push actual business destinations instead of popping to older instances; direct school management shortcuts return to the real opener. Preserve school-switch return origins and add tests.
- Add a current-letter bubble to school/error indexes and move the index 4dp right.
- School overview uses equal visible crest diameter plus Chinese name only, with no enclosing capsule or English label. Move campus selection directly above switch school.
- Remove personal tasks, materials and study-plan screens and all navigation entries; preserve imported records to avoid data loss.
- Fixed signing and build optimizations unchanged. CI and device checks pending.

# 1.1.9 (versionCode 55)

- Implement the selected Apple-inspired personal center: unframed, no-title account header without visual press indication; grouped neutral surfaces, consistent 23dp outline glyphs, inset dividers, full-width rounded press feedback, real school and account status, and light/dark contrast.
- Move school and academic management out of Settings, including Settings search; expose direct school/identity/academic routes from My, with a dedicated back stack that returns to My. Account shortcut also returns to My; existing Settings account entry remains.
- Preserve optional saved-password flow, school switch and credential isolation, fixed signing, and four-tab navigation; no changes to school API or login requests.
- Layout and device validation pending. 1.1.8 CI succeeded.

# 1.1.8 (versionCode 54)

- Remove the My tab page heading and account card surface, shadow and trailing chevron. Keep the avatar/name row clickable with accessibility button semantics and existing account navigation/haptics. Keep the school section and its existing settings destination unchanged pending the owner's decision.
- 1.1.7 CI succeeded; new layout and build pending validation.

# 1.1.7 (versionCode 53)

- Replace the legacy blur/gesture drawer with a blank 80%-width push drawer: the full-size page moves right, the exposed 20% is dimmed with a gray scrim. Open only from the top-left button. Close by left swipe, scrim tap or system back. Remove legacy drawer render/gesture code; do not intercept horizontal swipes when closed.
- Add a fourth independent "我的" tab to classic and Liquid Glass navigation, including a real account summary, school/campus verification, academic connection and personal tools, with shortcuts to existing settings pages.
- Make settings choice capsule and popup rows use a full-width clipped press highlight, including first/last padding.
- Add push-drawer geometry and navigation coverage; keep fixed signing and optimized CI. 1.1.6 CI succeeded. 1.1.7 CI and device motion verification pending.

# 1.1.6 (versionCode 52)

- Fill missing haptic interaction sources for authentication, QQ account, and academic buttons; bridge Glasmio tab selection to the app preference.
- Optional verified mobile academic password storage (default off), encrypted with Android Keystore AES-GCM. Detect explicit expired-session responses including HTTP 500 with code 401; retry once after saved-password login, stop on password rejection. Disconnect/school switch deletes credentials; update privacy policy.
- Default foreground auto refresh approximately every ten minutes, per-item refresh states and controls. Move term selection to grades and exams; keep current-term exam data for home.
- Replace schedule list with week/day time-grid, five visible weekday columns plus scrollable weekend, time pointer on current week/day, overlapping course lanes and clickable details. Add interval and current-date tests.
- CI, real school credentials, and device haptic/layout validation pending.

# 1.1.5 (versionCode 51)

- Nest unified identity authentication under School, after campus; rename BUPT academic query and reuse authentication field/button styles.
- Persist only the verified account-scoped mobile academic token using Android Keystore AES-GCM, restore on startup, clear on logout or school switch. Never store the password. Query results remain memory-only and are refreshed on restore; imported backups remain untouched.
- Automatically query schedule, grades, exams, classrooms and terms after connection; map validated known fields to native pages and home summaries, retain individual query and all-data refresh. Official classroom dates are China time; assignments remain separate.
- Update privacy policy and add fixture-based mapping and account isolation tests. Based on prior APK migration records and public wts_py interface fixtures; original project source and real school credentials unavailable. CI and live-account validation pending.

# 1.1.4 (versionCode 50)

- Optimize CI: enable Gradle task-output build cache and reuse the daemon, combine unit tests, lint, debug assembly and license scan in one invocation, retain an isolated signed release invocation. Keep configuration cache disabled and do not cache release package/signing outputs.
- Use the pinned upstream SFCompose source scanner to produce an equivalent stable host-candidate manifest for CI. The upstream cacheable packing task retains its component sources, catalog, script and keep-list inputs; both APK asset checks remain mandatory.
- Install only missing pinned Android SDK packages. Cache the official QQ SDK JAR; verify both downloaded ZIP and cached/extracted JAR against the matching SHA-256 values observed in two successful previous builds.
- Upload Gradle task timing profiles for comparing cold/warm builds. Preserve all tests, lint, runtime license inventory, package/version checks, certificate SHA-256 and QQ-approved MD5, artifact integrity checks and four ABI support.
- This release changes build infrastructure only; no UI or login changes. Performance improvement requires measured warm-cache CI runs.

# 1.1.3 (versionCode 49)

- Add A–Z error-code index using the school picker interaction; A = APP (shared/local), B = BUPT, T = TUST. Sort by prefix, preserve login/CAS/second-factor/network subgroups and current-error card.
- Canonicalize BUPT-specific login, CAS and network codes; keep old aliases accepted. TUST-specific codes remain TUST; common local errors use APP. Preserve safe error text and no credential disclosure.
- Remove IME-dependent minimum form height and SpaceBetween; the school switch link now follows the form with fixed spacing in scroll content, never anchored to the keyboard. Entire text has a 48dp minimum-height rounded clickable area; no underline. Keyboard can clip the lower content; scrolling is available, not overlay.
- Fixed signing unchanged. CI and physical IME validation pending.

# 1.1.2 (versionCode 48)

- School authentication footer is a normal child of the scrollable form, bottom-aligned only when enough viewport space remains. It never overlays inputs or the submit button; preserves selected school and existing drafts.
- Reorganize authentication diagnostics into six titled sections, with current error, cause and actionable guidance; retain all existing wire codes and redaction.
- Remove the Campus Assistant brand row from settings overflow (About remains in settings). Remove account identifier display and manual profile refresh, retain automatic foreground refresh and QQ authorization behavior.
- Prefer optional highest-resolution authorized QQ avatar field, fall back to known fields and retain previous valid URL when omitted; request original image size. No new permissions or QQ-number lookups.
- Fixed signing unchanged; CI and device verification pending.

# 1.1.1 (versionCode 47)

- Replace the application-wide Liquid Glass theme with a tab-bar-only choice. Classic pages, settings, menus, scanner and authentication remain Material3; retain the original Glasmio bottom bar and legacy preference migration. No restart for tab style changes.
- Keep the school switch entry visible above the IME; local offline HTML privacy policy, terms and license inventory use a restricted WebView. Remove obsolete glass scanner source, unused theme helpers and direct preference dependency. Record license audit and scan resolved dependencies in CI. Signing unchanged; CI/device verification pending.

# 1.1.0 QQ account phase one

- Integrate official QQ Connect Android SDK 3.5.20, APP ID 1906666851, consent-gated initialization, minimal user-info scope, callback handling, account profile and encrypted local session, expiry, logout, switching and consent withdrawal. Keep school identity independent; no APP Key or cloud services.
- Download the official SDK in CI; verify release certificate MD5 against approved QQ registration. Update privacy policy and dual-theme account UI. VersionCode 46. SDK download/build and real-device QQ authorization still require verification.

# 1.0.44 Native settings menu selection and uniform prominent buttons

- Replace custom settings overflow rows with GlasmioMenuItem for native capsule selection, press and drag feedback and release animation. Keep six entries, brand logo, 48dp pitch, 24dp glyph size and 16dp glyph-to-label gap; adopt native horizontal menu gutters and measure width accordingly.
- All shared Glass Prominent page buttons now use the 54dp small-capsule height, including the school picker confirmation and academic actions. Confirm uses matching 16dp screen margins in Liquid Glass. Classic and native alert dialogs remain unchanged.
- Add geometry regression coverage; 1.0.43 CI 48752286294 passed. Version 1.0.44/code45; new CI/device verification pending.

# 1.0.43 Native Glasmio settings motion and prominent actions

- Settings leading back control uses the shared Glasmio navigation header and page-keyed native transitions; the existing body route and classic transitions remain intact.
- Settings overflow uses GlasmioMenu opening and closing, keeps the source button visible, preserves row pitch and text/icon spacing, and dispatches navigation only after closing. Native menu inset is retained.
- Use native Large Glass Prominent buttons for school selection, confirmation, authentication, account and academic actions, and existing large official-system actions. Preserve the green school confirmation tint and destructive/disabled semantics; native alert dialogs remain unchanged.
- Version 1.0.43/code44; build and device acceptance pending. 1.0.42 CI 48747236733 succeeded.

# 1.0.42 Settings overflow terms entry

- Add 使用条款 to the settings top-right overflow in both themes, routing to the existing native terms page. Preserve shared row pitch, horizontal padding, icon gap, card width measurement and symmetric end padding; only one row is added. Home overflow remains unchanged.
- Extend spacing unit test to cover six rows. Version 1.0.42/code43; CI and device verification pending.

# 1.0.41 Compact SFCompose catalog and settings polish

- Pin official Glasmio v0.1.6 source in a Git submodule, substitute source modules in Gradle, enable official source scanning and retain runtime names. CI checks compact catalog, index, shards and required names in both APK variants and reports sizes.
- Restore Glasmio progressive bottom-edge blur around the settings root search bar, following the IME without adding blur to subpages. Rename icon switching and privacy policy labels in both themes, including restored navigation state.
- Version 1.0.41/code42. Previous 1.0.40 CI 48744564833 succeeded; this version build, size and device validation pending.

# 1.0.40 Settings popup controls and school wording

- Liquid Glass settings overflow keeps the top-right trigger visible throughout the existing in-window menu. Appearance, theme and campus use the native Glasmio 0.1.6 Pop-up Button with checked selection.
- Classic campus uses the same choice capsule and dropdown as appearance/theme. Remove the separate campus picker route; migrate a restored legacy navigation stack. Empty campus lists and school changes remain guarded.
- Both themes use 切换学校 in the school/identity pages and confirmation/error wording; retain authentication, theme confirmation/restart and data persistence behavior.
- Version 1.0.40/code41; CI and device acceptance pending. Previous 1.0.39 build 48740056128 succeeded.

# 1.0.39 Stable scanner exit and dead resource cleanup

- Liquid Glass home header and bottom bar use visibility-independent system-bar insets, matching the classic theme. Scanner fade and camera behavior remain unchanged; physical-device transition verification pending.
- Remove obsolete school-choice row and height alias, unused masked-ID helper and its obsolete test, unused filled tab-vector branches, and redundant imports/expressions where verified.
- Remove 20 legacy density-specific launcher PNGs: minSdk 31 uses the retained v26 adaptive icons. Retain launcher artwork, monochrome, previews, school emblems, maps and campus data.
- Version 1.0.39/code40; CI and device validation pending.

# 1.0.38 Restore native home menu and refine overflow spacing

- Compared the same-size 698x1536 screenshots: Campus Assistant regular icon centers about 116px apart; ChatGPT regular icon centers about 93px apart. Adjust shared menu center pitch from 60dp to 48dp (~20% tighter), end padding 10dp to 8dp, horizontal inset 16dp to 24dp, icon gap 14dp to 16dp. Content-measured width, original labels/brand version, equal center spacing and edge-inclusive pressed backgrounds for classic and in-window settings menus retained.
- Liquid Glass home: restore published GlasmioMenu and GlasmioMenuItem native morph, native press/drag, and close callback before navigation. Use explicit heightOverride = measured pitch × count + two native 10dp insets. Native stock menu retains its own 20dp icon gutter, horizontal padding and highlight geometry (not app-owned full edge highlight); no custom fork. Settings retains in-window menu to avoid rapid-back popup artifacts.
- Remove all app-added campusGlassOutline modifiers/helpers from 1.0.37; preexisting borders and upstream material rims remain. Keep scanner fade, positions, shared toolbar, native navigation, dark mode correction, signing and other functionality unchanged.
- Version 1.0.38/code39. CI and device acceptance pending.

# 1.0.37 Overflow layout, scanner positioning, and glass outlines

- Both themes' home/settings overflow use common 24dp icon slots, 60dp center pitch (scales with font scale), 10dp extra first/last edge inset, measured label width, and edge-inclusive pressed backgrounds. The final version row uses the same pitch as all other rows; the title and subtitle are centered in the slot. Glass home popup now uses the same in-window panel as settings so native popup content insets cannot leave dead edge strips; its former Glasmio menu morph is replaced by the existing in-window reveal. The stock Glasmio navigation bar and its optical/gesture pipeline are unchanged.
- Liquid Glass scanner: 220ms fade both ways as classic; gallery left/torch right 52dp, shared GlasmioTopBar and shared leading button size/geometry with home, back arrow. Camera preview still mounted after enter and removed before exit; live TextureView is excluded from sampled glass and controls use camera-safe non-sampling fallback.
- Shared closed-contour outline in light/dark for app-owned Clear icon buttons/search/menu/drawer footer, card/group/settings capsule, external action and scanner controls. Native Glasmio navigation and library internal components keep their own renderer outlines. No device-side visual proof yet; verify all screens, theme modes, press edges, camera contrast, system insets and animations on target phone.
- Version 1.0.37 / code 38; signing/package/SDK unchanged. CI pending.

# 1.0.36 Restore original Glasmio navigation

- Owner requested restoration of original Glasmio 0.1.6 navigation motion, followed by a color-only integration. Removed MaskedGlassNavigation and its obsolete geometry tests; reinstated the published GlasmioNavigationBar without modifying library physics, lens geometry, gestures, or shader. Only the app-local navigation palette and existing classic outline icon resolver are supplied. No app navigation haptic.
- Normal ink uses opaque gray (light #66666B, dark #AAAAAF); selected/lens accent uses black in light, white in dark. Do not collapse accent into content. The vector resolver is independent of selected route so whole-icon fill cannot jump on route changes. Keep both original upstream rendering planes and their color-filter behavior.
- Important: Glasmio's native resting selection filter is still upstream-controlled; the exact per-pixel color behavior during all transitions must be verified on a physical device. No claim of an exact independent pixel mask; no fork or custom gesture code. Settings/search/scanner changes from 1.0.35 retained. Fixed signing and package unchanged. CI pending.

# 1.0.35 Liquid Glass refinements

- Liquid Glass navigation uses Glasmio Clear surfaces with one moving capsule geometry and complementary path clips for original/selected icon planes. Route only drives destination/semantics, not glyph tint or fill. No tab haptics. The public stock navigation component is replaced by a host using the same Glasmio material renderer; gesture feel is not identical to the upstream stock component.
- Search X grows as a whole fixed circle, never clipped into a narrowing slot. Opening spring, existing IME close progress. Settings overflow becomes in-window Clear surface with 70dp minimum brand row and content-driven height; single owner of back handling removes it before exiting. Clip settings transition and consume extra back during exit. OS predictive back artifact still requires device validation.
- New scanner: rounded aperture, top-left close, centered gallery/flash capsule, opaque vertical panel transition; native preview mounts after entry and unmounts before exit. Camera-safe translucent controls, no live camera backdrop sampling. Existing scanner business flows preserved.
- Classic theme design unchanged. Version 1.0.35 / code 36. Package/signing unchanged. CI and device tests pending.

# 1.0.34 Liquid Glass fixes

- Only Liquid Glass mode: upstream Glasmio Clear diffusion 0; settings header/search use explicit Clear surfaces and stable full-window opaque background recording, independent of IME resizing. Search retains original keyboard-inset close timing and avoids compositing a fading sampled layer. Actual device verification pending.
- Main overflow and settings menu use original icons, 204/218dp widths, and defer navigation until menu onClosed; scanner enters/exits as an opaque independent overlay (no whole-screen camera fade) and hides main floating bars during scanning. TextureView remains outside page sampling; camera-safe controls use translucent dark fill, not fake camera backdrop capture.
- Glasmio tab symbol resolver uses classic home/calendar/four-dot vectors and no app haptic. Other Glasmio actions bridge to app haptic preference; existing classic press-source behavior unchanged.
- Reuse classic drawer gesture, layout, regional blur, restore settings return behavior; Clear glass footer controls in Liquid Glass mode. Remove the sheet drawer implementation.
- Existing business/data/signing configuration preserved; 1.0.34 versionCode 35. CI and iQOO device validation pending. Need specifically inspect screenshots/IME transitions, popup close -> scanner, haptic coverage and drawer drag.

# 1.0.33 Glasmio theme migration candidate

- Actual Glasmio 0.1.6 upstream, source reference 8cd9a9416a3a57dad41dc43f5d4c4137d9006e13. Replaces custom Haze/AGSL bottom bar, deletes GlassMotion/GlassAgslLens/LiquidGlassBottomNav and their tests. Classic UI remains selectable. Theme labels: 经典 / Liquid Glass. Appearance (system/light/dark) remains independent.
- DataStore migrates navigation_style=glass to design_theme=liquid_glass, waits for successful persistence before starting a new MainActivity task; new activity reloads saved appearance and design. No process kill or data deletion.
- Build candidate changes minSdk 26 -> 31, compileSdk 37.1, AGP 9.4.1, Gradle 9.6, JDK 21, Kotlin compose plugin 2.4.21 and Compose BOM 2026.09.00 to match upstream. targetSdk and fixed-signature configuration remain unchanged. This intentionally stays in PR until owner accepts Android 8–11 installation loss and CI validates the artifacts.
- Main tabs, backdrop host, header, drawer sheet, shared page/card/list, settings rows/preferences, search/header, confirmation dialogs and basic school credential fields use Glasmio in Liquid Glass mode. Some bespoke course grids, scanner, maps, school picker, auth controls and business detail layouts still need visual audit/conversion. Native navigation stack remains Navigation Compose, not Navigation3; original screen animations retained where not migrated. This is a partial migration, not complete one-to-one replacement.
- Upstream Apache-2.0 applies to original code; third-party icon assets / Apple artwork have separate terms. No SF Pro font or upstream demo wallpapers copied. Review AAR asset redistribution before release; keep upstream legal notices.
- CI and physical device verification pending. Upstream 0.1.6 artifact availability has not independently been verified. Test theme persistence/restart, both themes, API31 and API33+, all business routes, IME, modal backdrop, signing and upgrade. Do not merge if incompatible.

# 1.0.32 — optical liquid glass

- Base: main 92fe538; 1.0.31 CI 48695164541 succeeded including fixed-signature release.
- API 33+ applies RuntimeShader RenderEffect to a dedicated Haze-drawn rectangular backdrop; the glyph row is a sibling and is never sampled. SDF/smin, inward radial UV warp, 2dp dispersion band, diagonal rim, inner Fresnel and bottom inner shadow. Haze radius reduced to 5dp light / 7dp dark. The optical model is an approximation, not Apple proprietary rendering.
- API 31–32 keeps Haze at 15dp, no RuntimeShader, with three-pass geometric lighting and area-conserving motion. API 26–30 never attaches Haze; uses geometric material and 14dp shadow. No measured FPS claims.
- Press scale 1.10, damping .55, magnetic icon translation up to 5dp, spring scale, original route and haptic semantics. Full page background is captured; bottom spatial blur remains off for glass. No signing or business changes.
- Adjust GlassOptics.forTheme in GlassMotion.kt: refractionStrength dimensionless (1.0 = 7dp edge deflection plus 7.5% center contraction); dispersion in dp (red/blue +/- value at edge, zero after 2dp); blurDp, tintAlpha. Keep combined tint <= .12. Device tests for shader compilation, actual backdrop, gestures, clipping, dark/light, performance and fixed-signature upgrade pending; CI not yet verified at authoring.

# 1.0.31 — Floating Liquid Glass navigation

- Base: main e11a3933; minSdk 26, compile/target 36, Kotlin 2.1.21, Compose BOM 2025.05.01. Haze 1.6.5 uses Compose Multiplatform 1.8.0 / Kotlin 2.1.0 dependencies; confirm resolved AndroidX 1.8.2 in CI.
- API 33+: Haze + cached RuntimeShader / ShaderBrush with rounded-box SDF, polynomial smooth minimum and simulated optical lighting. API 31–32: Haze (explicitly enabled on API 31) + area-conserving Canvas. API 26–30: no Haze source/effect or AGSL initialization; gradient, shadow and 1dp rim. Device shader initialization failure falls back to Canvas.
- The underlying page no longer has its separate bottom spatial blur in glass mode. Existing top, drawer, settings and classic navigation effects remain. Source captures the placed page; the overlay is a sibling.
- Keep 98dp + system inset page bottom clearance, three NavHosts, route callbacks, accessibility labels, and the persisted appearance switch. Drag owns the complete capsule region while the drawer is closed; selection commits once on release with slot-normalized velocity, spring, rubber band and center-cross haptics. Original icon glyphs retained.
- AGSL simulates specular/refraction-like light, not true optical ray tracing or per-pixel background displacement. Blur/AGSL, API 31 vendor behavior, gestures, list scroll, frame pacing and real device install must be tested. CI not yet verified at authoring. No signing changes.

# Changelog

## 1.0.30 (VersionCode 31) — 待 CI
- 学校统一身份认证页：天津科技大学校徽裁剪透明外边距，与北邮校徽统一可见直径约75.17dp，白底限定在校徽内部，不再绘制外圈白色背景。
- 设置首页将触觉反馈、外观和应用图标收纳至常规，常规和权限管理共用胶囊；常规页四个独立胶囊按触觉反馈、外观、主页面导航、应用图标排列。外观与导航共用右侧弹出选择卡，当前项带勾，箭头翻转；选择即时生效。
- 新增经典/液态玻璃底部导航样式，默认经典，DataStore 持久化；玻璃样式利用现有页面区域模糊、半透明浮动胶囊、高光描边和滑动选中镜片模拟玻璃效果，保留三个标签及页面栈；不改顶部导航、固定签名或业务逻辑。真机视觉和 CI 待验证。

## 1.0.29 (VersionCode 30) — 待 CI
- 将学校选择器的更换学校标题改为切换学校；确认时根据原页面栈返回学校统一身份认证或学校，首次从设置选择学校仍进入学校概览；保留原有退出认证确认、学校隔离及输入草稿机制。
- 学校选择/切换底部确认胶囊使用深浅色绿色配色，保留禁用与加载状态。
- 实时教务查询移出设置首页，仅在选择北京邮电大学时于学校概览常用校区下方独立显示；页面仍要求当前北邮身份认证。固定签名不变，CI 与真机验证待完成。

## 1.0.15 (VersionCode 16) — 待 CI
- 1.0.15 / 16：学校认证学工号/密码固定外部标签与胶囊输入框，非浮动；学校选择和身份信息行共用 58dp 最小高度，学号完整显示，顶部学校校徽使用 APK 内置矢量资源（SVGLOGO BUPT，保留来源），移除成功状态标题下的小字；异常提示保留。
- 键盘弹出时关闭底部区域空间模糊，设置搜索栏底部渐变与阴影改为实色无阴影，子设置页不再绘制无意义底部模糊；顶部效果保持。主页面也按键盘显示状态关闭底部模糊。
- 首页与设置右上菜单恢复独立 Popup 卡片，6dp 间距、24dp 圆角、固定窗口与宽高、轻微等比缩放淡入淡出（180/140ms），保留按钮、菜单内容和现有阴影体系；空间不足时向上弹出。移除按钮形变和旧几何测试，新增弹出定位测试。
- 1.0.14 CI 48506806267 成功，固定签名不变，新 CI/真机效果待验证。

## 1.0.14 (VersionCode 15) — 待 CI
- 1.0.14 / 15：按所有者参考图重构账户页，使用学校标题、头像、三行身份信息卡、操作卡和独立红色清除按钮；学号默认脱敏，真实姓名来自已校验身份，无身份时显示未认证，不用示例数据。深浅色沿用现有主题与阴影规范。
- 增加更换学校子页及 DataStore 学校配置，当前仅支持 bupt；选择当前学校不影响认证记录。重新校验与切换账号进入独立认证路径，前者预填当前学号、后者为空；清除本机记录前二次确认。设置搜索可找到更换学校。未修改学校认证网络协议。
- 基于 1.0.13 CI 48496132805 成功；新 CI 和真机视觉待验证。固定签名不变。

## 1.0.12 (VersionCode 13) — 待 CI
- 1.0.12 / 13：北邮 CAS 接入预研及可配置客户端。使用官方外部浏览器、HTTPS App Link、随机一次性 state、学校 serviceValidate 校验、学工号及姓名解析；Android Keystore AES-GCM 加密保存最后校验的身份，不保存密码、Cookie、票据，不写入本机备份。设置认证页、账户及首页姓名联动。
- 未获得 Campus Assistant 专属注册 service/属性授权及 HTTPS 域名，默认禁用自动身份绑定；官方教学云入口可使用。身份缓存不等于有效在线会话；重新认证利用浏览器已有 SSO（是否有效由学校决定）。退出仅清本机记录。
- 基于 1.0.11 CI 48490187341 成功；新增 CAS XML 解析测试，CI、学校授权及真实账号端到端验证待完成。固定签名保持不变。

## 1.0.11 (VersionCode 12) — 待 CI
- 全局三瓣阴影峰值 alpha ×0.5，扩散距离及纵向偏移 ×1.5，采样 18→24，菜单阴影范围 21dp，预留 23dp；保留层级和深色比例。
- 设置输入非空显示内部清空 X；外部 X 和系统 IME 收起只结束编辑，不清除关键词与结果；子页返回保留搜索。无匹配时居中圆角搜索图标及“无匹配的设置”。
- 录屏显示旧 Popup 动态尺寸时向屏外溢出、整卡从右侧进入。改为最终尺寸恒定的 Popup 与显式锚点定位，内部实际绘制矩形从 48×48dp 至内容宽高，右边界及顶部固定，24dp 圆角不缩放，首尾按压保持整卡裁切，过渡期间禁用菜单项。新增几何及阴影测试。
- 1.0.11 / 12，基于 1.0.10 CI 48487672261 成功；固定签名不变，新 CI 和真机待验证。

## 1.0.10 (VersionCode 11) — 待 CI
- 统一 CampusElevation 视觉层级（Flat / Content / Floating / Menu / Modal），三瓣高斯衰减阴影，18 段 alpha 按 source-over 反解，兼容当前 Compose，不新增图形依赖；深色降低黑影，沿用表面与描边。已接入业务卡片、设置卡片、悬浮控件、展开菜单及导入对话框。
- 主菜单实际尺寸从 48dp 按钮扩张至内容宽高，固定 24dp 圆角、同顶同右锚点、首尾行贴边裁切，压态填满圆角范围；设置菜单沿用独立锚点及边距。
- 扫一扫全屏沉浸式相机、中心缩放淡入淡出（300/240ms）、退出暂停相机并恢复系统栏；系统选择图片，限制解码最长边 2560px、本地 ZXing 多方向和反色识别，保留复制、手动打开链接和手电筒；无相机授权也能选图。
- 1.0.10 / 11，基于 1.0.9 CI 48485498335 成功；固定签名不变，CI、真机相机、动画、渲染性能待验证。

## 1.0.9 (VersionCode 10) — 待 CI
- 左侧栏底部按钮在纵向拖动及惯性滚动时原地淡出，停止后原地淡入（130/190ms，按录屏估算）；不修改底部按钮位置或大小。滚动期间禁止误触。
- 三个主标签 NavHost 常驻，稳定布局只放置当前标签；取消页面互相淡出造成的空白帧，保留独立返回栈及列表位置；列表缓存按标签和业务路由隔离。
- 设置首页移除账户、应用偏好、数据管理、关于的分组小字，保留原有卡片分组和功能。
- 主界面与设置共享浮层采用有透明留白的圆角渐变软阴影，避免原生窗口阴影被矩形边界截断；菜单展开主体快速不透明，保持原锚点、宽度和动效。
- 1.0.9 / 10，固定签名保持不变；1.0.8 CI 48461788620 成功。新 CI、设备逐帧比对待验证。

## 1.0.8 (VersionCode 9) — 待 CI
- 按页面路由保存列表索引和像素偏移，业务和设置页面返回时恢复；保留独立标签导航栈。页面内教室筛选及设置搜索保留，移除全局业务搜索页面、顶部/侧栏/更多搜索入口及路由。
- 主菜单自适应文字宽度，保留展开过渡；添加真实相机扫码页（ZXing、本地二维码/条码识别、授权、复制、手电筒、明确点击打开 HTTP/HTTPS 链接）。设置应用偏好新增权限管理及系统权限入口。
- 开关采用截图黑白配色、56×34dp 自定义滑块；设置搜索叉号打开统一时间轴、收起继续跟随 IME；设置右上角信息按钮弹出锚定菜单（问题反馈、帮助、隐私、开源许可、版本），实际内容按项目可用功能组织。
- 1.0.8 / 9，基于 1.0.7 CI 48457358571 成功；新 CI 和设备相机、滚动恢复与动画待验证。

## 1.0.7 (VersionCode 8) — 待 CI
- 浅色底栏取消透明黑色与浅灰的 RGB 插值，改为固定选中颜色的 alpha 过渡；离开选中态即清除背景，避免两个灰色胶囊同时出现；图标外轮廓、触觉反馈和固定尺寸不变。
- 按所有者截图采样：深色主背景 #000000，悬浮控件 #303030，选中胶囊 #1F1F1F；统一主界面、设置及冷启动窗口。保留现有功能性强调色。
- 右上角菜单替换为原生 Compose Popup：与顶部胶囊顶端、右端对齐，224dp 宽、24dp 圆角、图标与文字分行、分隔线；从右上角展开/收回，缩放与透明度共用过渡，220/170ms 为依据视频估计。保留校园业务入口，不引入 ChatGPT 聊天专属按钮。外部点击/返回关闭。
- 1.0.7 / 8；基于 1.0.6 CI 48358668589 成功，当前 CI 和真机动画对比待验证。

## 1.0.6 (VersionCode 7) — 待 CI
- 在所有者确认后将业务菜单重构并入 1.0.6 / 7：统一 BusinessNavigation 业务注册表、三主入口独立返回栈、首页真实离线摘要、更多分类、全业务搜索、课程详情、校园通知与个人记录独立页、设置分组。保留外部官方网页、当前备份协议、固定签名及现有视觉动画。
- 仅一个已导入课表学期可用，不伪造学期切换或实时数据；当前 CI 和设备导航状态恢复测试待验证。
- 底栏实心/描边共用外轮廓，保留固定尺寸；不改动导航业务结构。
- 搜索 X 仅请求 IME 收起，宽度、叉号透明度/缩放/位置跟随真实 IME Insets 同一进度；无软键盘时回退到 260ms。
- 首帧等待持久化主题和初始 insets；系统窗口采用中性深色启动背景、禁用旧启动预览，API 31+ 同步应用级夜间模式。
- 删除 10 个已替换且不再引用的旧自适应前景 PNG；保留现用预览、monochrome、密度回退与地图等业务资产。不启用全量 R8 混淆。
- 业务菜单树仅设计提案，等待所有者确认后实施。CI、真机逐帧动画和冷启动未验证。

## 1.0.5 (VersionCode 6) — 待 CI
- 侧栏底部按钮仅透明度渐变，不再位移、缩放或模糊；按压显示局部圆形色层。
- 底部导航固定 74×48dp，选中和按压不改变尺寸。
- Adaptive Icon 直接复用设置预览图，按 108dp 层 / 72dp 可见窗口匹配标志比例；Android 13+ 使用原子别名切换。桌面外框尺寸、蒙版及主题着色由系统启动器决定。
- 设置「外观」上方新增「触觉反馈」开关，默认开启，DataStore 持久化；使用系统轻触反馈，尊重系统振动设置。
- 1.0.5 / 6；CI、真机图标和振感未验证。

## 1.0.4 (VersionCode 5) — 已合并 main，待 CI 验证
- 替换应用默认与备选品牌图标为两套全新设计图标（不使用北邮蓝），提供完整 Adaptive Icon（纯色背景层 + 66dp 安全区前景层 + Android 13+ 单色主题图标层 `monochrome` + 全密度回退）。默认启用深色图标。
- 在「设置 → 外观」下方新增独立入口「应用图标」（右侧显示当前名称），移除设置首页「常规」入口及其子页；支持底部设置搜索直达。
- 新增「应用图标」子页：沿用右滑渐显动画，并排大圆角卡片预览深色/浅色图标及选中勾标；点选后在 `onStop` 退回后台时执行 `activity-alias` 切换（先启新再禁旧），避免设置页被系统意外关闭。
- 「关于」页顶部联动展示当前选中的应用图标。
- 新增 `AppIconTest` 单元测试；固定签名发布与 iQOO 13 / OriginOS 真机测试待 CI 与设备验证（首次由随机 Debug 签名迁往固定签名需先导出备份并一次性卸载旧版；更换 `activity-alias` 后旧桌面快捷方式可能需要重新打开）。


## 1.0.3 (VersionCode 4) — 待 CI
- 侧栏菜单不显示当前路由选中背景或特殊字重，保持按钮命中范围。
- 底栏纯色主体不变，独立渐变由 16dp 扩至 36dp；真实模糊遮罩按底栏及系统栏高度单独计算。
- 搜索框宽度与关闭按钮的淡入淡出、缩放使用同一动画进度，沿用 IME 和失焦关闭逻辑。
- 设置首页及所有子页进入时从右侧滑入并渐显；返回时反向滑出，子页栈保留实际上级。
- 关闭搜索的专用参考视频本轮未提供，动画参数为暂定；真机及 CI 待验证。


## 1.0.2 (VersionCode 3) — 待构建与固定签名发布
- 根据两张截图与录屏调整侧栏：空白点击关闭，主要入口整块圆角胶囊点击，次级入口随文字宽度。
- 每次触摸只判定一次横纵方向；纵向主页面手势不打开侧栏，打开侧栏时主页面不参与触摸。
- 系统返回优先关闭侧栏；主页面顶栏按钮完全不透明，保留背景渐变模糊。
- 设置页原地交叉淡入淡出，保留侧栏下层状态。
- 新增手势方向判定单元测试；真机、动画及签名覆盖升级仍待验证。


## 1.0.1 (VersionCode 2) — 待固定签名发布
- 纳入 1.0.0 界面修复，默认补丁版本递增；关于页显示实际版本。
- 新增 PR 版本门禁、固定签名发布与签名证书核验。未配置密钥不产出交付 APK。
- 历史 UI 构建 48254911533 已通过单元测试、Lint 和 APK 校验；本版本 CI、正式签名与真机覆盖升级待验证。


## 1.0.0 (VersionCode 1) — Debug APK 已构建，Lint 待修复验证
### 变更
- 由历史工程“北邮小助手 原生预览 0.3.7（VersionCode 178）”迁移：基础工程 ZIP + 历史增量脚本在本地重放后，作为源码直接提交
- 品牌：应用名 Campora；Android applicationId / Namespace / Kotlin package `cn.campora.app`；Kotlin 目录 `kotlin/cn/campora/app`
- 版本重置为 1.0.0 / 1
- 当前备份校验：只接受 `cn.campora.app`，不接受其他应用标识
- 新增 Gradle Wrapper 8.13、GitHub Actions CI、release 签名配置（环境变量）
- 历史脚本不再参与构建，已从工作树移除（保留在 Git 历史/备份分支）

### 实际测试结果
- 本地重放历史脚本：成功（未做 Android 编译；本机无 Android SDK）
- Kotlin 编译、单元测试、Debug APK 构建及产物验证：通过；Lint：失败（Scaffold padding 未使用，历史 CI 非阻断）。
- 真机测试、升级测试：**未测试**
- GitHub Commit：`2c5f0a4d297eb568f63a836ea6d86882cd26f8fb`；[Actions 48246103170](https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170)。尚无正式签名发布或真机测试证明。

### 后续维护（未发布）
- 修正 Scaffold padding、CI 质量门禁、共享交接规则；新提交测试结果以对应 PR / Actions 为准。

- 修复上一轮 Lint 48357668010 发现的 API 27 主题属性与 minSdk 26 冲突；应用运行时系统栏仍由 WindowCompat 控制。业务入口保留来源返回路径，侧栏主入口与底栏才切换独立标签栈。待新 CI 验证。

- 1.0.12 同版本认证实验：参考 byrdocs/bupt-auth MIT 源码，原生 Kotlin/OkHttp 学校登录、手动验证码、一次性票据 CAS 校验、教学云 token 换取和 refresh_token 刷新、Keystore 加密保存、清除本机会话。默认 CAS 身份校验模式不需要自建回调；教学云 token 路径需学校授权公开 native client（CAMPUS_UCLOUD_CLIENT_ID），不嵌入其他项目客户端密钥，不绕过双因素认证。本人真机端到端未测试。

1.0.13 / 14：针对用户反馈认证失败，修正 Android DOM 解析器兼容性（UTF-8 单次解码、预拒绝 DTD/实体、拒绝外部解析），区分 LOGIN、CAPTCHA、CAS、STORE、网络错误码，无敏感数据日志；自动加载认证页面、支持重新加载。1.0.12 CI 48494504334 成功，但失败阶段尚未取得，不能确认根因；学校实际账户端到端待验证。固定签名不变。

- 1.0.14 同版本修正：学校身份页与独立应用账户分离。账户仅预留 QQ 登录/独立账户，未接入时显示未登录；所有学校身份及选择归入学校统一身份认证。
- 未认证页只显示学校选择、学工号和密码的胶囊浮动标签输入框及认证按钮，按下认证才准备学校表单并提交普通账号密码登录。移除验证码输入和获取流程；若学校实际要求额外验证则停止并显示错误，不规避校方限制。不保存密码。
- 已认证页显示真实身份卡、更换学校、退出认证。更换学校先提示其他学校需要退出认证；实际选择不同已支持学校须确认后清理旧身份，取消及重新选择北邮均保留认证。当前仅北邮。退出只清本机学校凭据，独立账户不受影响。
- 版本仍 1.0.14 / 15，固定签名不变。上一轮 CI 48502804541 成功，新 CI 和真实认证、UI 测试待验证。

- 1.0.15 同版本修正：仅当普通设置子页面的键盘单独出现、且没有应用底部控件时关闭底部空间模糊；键盘收起恢复。设置搜索栏（包括键盘弹出期间）的模糊、渐变、阴影恢复，主页面底部导航和原留白恢复；顶部及侧栏模糊不变。新增四种状态组合单元测试，固定签名与版本号不变。

- 1.0.15 同版本调整：左滑菜单底部返回、设置按钮不再响应纵向拖动或惯性滚动，固定位置、透明度和可点击状态；仅保留侧栏打开/关闭的原地淡入淡出和按钮自身按压反馈。

- 1.0.15 同版本调整：设置底部空间模糊仅在带搜索栏的一级菜单启用，与键盘状态无关；所有设置子页面（含更深层页面）始终关闭底部模糊。顶部模糊、搜索栏渐变和阴影、其他业务页面及侧栏保持不变。更新底部模糊策略测试。
