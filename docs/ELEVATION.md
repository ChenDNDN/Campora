# Campus Assistant Elevation Design System
## 参考
- Android Compose： https://developer.android.com/develop/ui/compose/graphics/draw/shadows
- Material 3： https://developer.android.com/develop/ui/compose/designsystems/material3
- Compose graphics layer 裁切： https://developer.android.com/develop/ui/compose/graphics/draw/modifiers
## 原则
页面平面不投影，内容卡片弱阴影，悬浮控件中等，菜单与模态更高。统一光照方向向下；黑色主题靠色调与边缘，不用重黑影。
每个高度配置接触、环境、方向三瓣，每瓣给定 extent=2.5sigma、y 偏移、peak alpha。目标累计透明度 A(d)=peak*exp(-0.5*(d/sigma)^2)，从外到内按 alpha=(A_next-A_prev)/(1-A_prev) 合成 18 个圆角轮廓。此为离散高斯轮廓近似，不是逐像素卷积。黑色主题乘 0.42。先绘制阴影、后 clip 与填充。Popup 预留至少 14dp 外边距以容纳最大菜单阴影，Modal 使用系统对话框留白。
## 使用
```kotlin
Modifier.campusShadow(CampusElevation.Floating,24.dp)
    .clip(RoundedCornerShape(24.dp))
    .background(MaterialTheme.colorScheme.surfaceVariant)
```
不要在整个滚动容器、底部导航选中态、普通列表行重复叠加阴影；按压用局部填充。避免多个半透明离屏图层。测试不同密度、深浅主题、滚动、快速开关菜单以及渲染帧时间。默认参数集中在 CampusElevation.kt。

## 1.0.11 默认调整
峰值 alpha ×0.5；扩散距离、y 偏移 ×1.5；每瓣 24 段。菜单阴影最大 reach 21dp，Popup 预留 23dp，窗口尺寸恒定，只改变内部绘制矩形。1.5 倍指线性扩散距离而非二维面积。
