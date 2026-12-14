# Campora 1.2.25 / 82（视觉识别与原生 Liquid Glass）

2026-12-15 | 分支 chatgpt/visual-identity-liquid-glass-1.2.25 -> PR CI 通过后按保护规则合并

- 基于 main 1.2.24 / VersionCode 81，跟踪 Issue #46。
- 深浅色语义色改为翡翠绿 + 石墨灰 + 象牙白；图标资源的品牌图稿颜色保持原样。
- Glasmio 0.1.6 采用原生默认 Regular 扩散配方（0.5）与 adaptiveColorScheme；玻璃表面不叠加品牌色，选中内容使用主题翡翠 accent。保留原生背景采样、Control Lens、折射和弹簧动画。
- 新增 DataStore「减少透明度」偏好，默认关闭，仅在 Liquid Glass 模式显示。
- 减少动态效果遵循 Android / Compose 系统动画缩放。
- 版本递增至 1.2.25 / 82。
- 自动化 CI 与固定签名 Release 构建待 PR 检查；iQOO 13 / OriginOS 深浅色、背景采样、按压镜片、系统栏及减少透明度实机验收待测试。

