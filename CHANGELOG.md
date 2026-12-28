# Changelog

All notable changes to ZenKit Paint will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- 占位自适应图标：`zenkit-app-icons`（v1 / v2）均未包含 `paint` 资产，按 ZenKit 图标规范先绘制青蓝渐变底 + 白色画笔与颜料滴矢量图标，接入 anydpi-v26（含 round 变体），待正式资产产出后替换。
- 纯 Kotlin 领域层与单元测试：固定逻辑画布（1080×1440，3:4）、笔画与橡皮擦模型、`PaintSession`（画笔参数、采样去抖与边界夹取、撤销 / 重做、可撤销清空与底图切换、历史上限与底图引用追踪）、`BrushSizes`、`ColorPalette` / `ColorMath`（HSV 互转、亮度判断、十六进制解析）、`ImageFit`（底图等比居中）、`ExportNaming`、`ThemeMode` / `SettingsCodec`、`PermissionPolicy`，附 7 个测试类共 49 项 JVM 单测。
- 数据层：`BackgroundLoader`（相册选图解码并等比缩小到画布量级，Android 9+ 用 `ImageDecoder` 处理 EXIF 方向，Android 8.x 用 `BitmapFactory` 两段采样）、`DrawingRenderer`（1080×1440 白纸 + 底图等比居中 + 独立透明笔画图层，橡皮擦以 `PorterDuff.Mode.CLEAR` 镂空，路径平滑与预览一致）、`PaintingExporter`（Android 10+ 走 MediaStore `RELATIVE_PATH` + `IS_PENDING` 写入 `Pictures/画图`，Android 8/9 走旧版文件 + `DATA` 列并处理重名；分享文件写入缓存 `share/` 目录并经 FileProvider 授权，自动清理 24 小时前旧文件）、`PaintSettingsStore`（外观模式 SharedPreferences 持久化）、`AppContainer` 手动依赖容器。
