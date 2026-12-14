# Liquid Glass 规格（Campora 1.2.25）

- 固定 Glasmio 0.1.6，不升级上游依赖。
- 使用 Glasmio 原生 Regular 扩散配方：glassDiffusion 默认值 0.5；启用 adaptiveColorScheme。
- 玻璃表面保持原生中性材质，不叠加翡翠色滤镜；翡翠色仅作为 selected-content accent。
- 保留原生 backdrop sampling、Control Lens、真实折射、边缘高光、按压抬升、拖动形变、滚动响应与弹簧动画。
- 新增持久化「减少透明度」无障碍偏好（默认关闭），由 Glasmio GlassAppearance.reduceTransparency 处理。
- 减少动态效果继续响应 Android / Compose 的系统动画缩放。不要添加未接入 Glasmio 内部 motion clock 的虚假应用内开关。
- 不改变底栏尺寸、布局、四标签、触控区域、Classic 标签栏或页面转场。
- iQOO 13 / OriginOS 真机视觉、背景采样和性能仍待验收；不宣称与 Apple 原生引擎像素级一致。

---

