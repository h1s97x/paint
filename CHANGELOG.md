# Changelog

All notable changes to ZenKit Paint will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- ZenKit v2 统一画图图标：工程初始化时图标包尚未包含 `paint`，先以占位自适应图标过渡；`zenkit-app-icons-v2`（v2.1）补全 `paint` 资产后替换为正式图标——`paint-background.png` / `paint-foreground.png` 作为自适应前后景（`mipmap-xxxhdpi`），`paint.png` 缩放为 mdpi / hdpi / xhdpi / xxhdpi / xxxhdpi 五档 `ic_launcher.png` 与传统圆角兜底 `ic_launcher_round.png`，`mipmap-anydpi-v26` 引用 `@mipmap/ic_launcher_background` 与 `@mipmap/ic_launcher_foreground`。
- 纯 Kotlin 领域层与单元测试：固定逻辑画布（1080×1440，3:4）、笔画与橡皮擦模型、`PaintSession`（画笔参数、采样去抖与边界夹取、撤销 / 重做、可撤销清空与底图切换、历史上限与底图引用追踪）、`BrushSizes`、`ColorPalette` / `ColorMath`（HSV 互转、亮度判断、十六进制解析）、`ImageFit`（底图等比居中）、`ExportNaming`、`ThemeMode` / `SettingsCodec`、`PermissionPolicy`，附 7 个测试类共 49 项 JVM 单测。
- 数据层：`BackgroundLoader`（相册选图解码并等比缩小到画布量级，Android 9+ 用 `ImageDecoder` 处理 EXIF 方向，Android 8.x 用 `BitmapFactory` 两段采样）、`DrawingRenderer`（1080×1440 白纸 + 底图等比居中 + 独立透明笔画图层，橡皮擦以 `PorterDuff.Mode.CLEAR` 镂空，路径平滑与预览一致）、`PaintingExporter`（Android 10+ 走 MediaStore `RELATIVE_PATH` + `IS_PENDING` 写入 `Pictures/画图`，Android 8/9 走旧版文件 + `DATA` 列并处理重名；分享文件写入缓存 `share/` 目录并经 FileProvider 授权，自动清理 24 小时前旧文件）、`PaintSettingsStore`（外观模式 SharedPreferences 持久化）、`AppContainer` 手动依赖容器。
- 画图界面与交互：Compose 双图层画布（纸面层含白纸与等比居中底图，笔画层独立离屏渲染，橡皮擦镂空露出底图；触摸坐标按视图尺寸映射到 1080×1440 逻辑画布）；顶栏提供相册底图（已设置时可更换 / 移除）、保存到相册、分享、外观设置；底部工具面板提供画笔 / 橡皮切换、撤销 / 重做、带确认弹窗的清空、13 色预设色板与 HSV 三通道自定义取色、笔宽滑杆与实时预览圆点；外观支持跟随系统 / 浅色 / 深色并同步状态栏与导航栏图标明暗；Android 8/9 保存前按需申请旧版存储权限；处理中遮罩与结果 / 失败提示条；手写矢量图标集（`PaintIcons`）与 `PaintTheme`（基于 `ZenKitTheme` 的明暗调色板）。
- 视觉动效：`PaintMotion` 统一时长（140 / 240 / 360ms）、标准缓动与两级弹簧；图标按钮按下缩放回弹；画笔 / 橡皮分段切换底色与文字颜色平滑过渡；色块选中圆环弹出渐显、色块轻微放大，自定义取色入口同款选中反馈；取色弹窗预览色块随滑杆短缓动跟随；笔宽预览圆点平滑跟随滑杆；画布空白提示首笔落下淡出、清空 / 撤销回空时淡入并轻弹；处理中遮罩淡入淡出。
- 无障碍：画布、预设色块与自定义取色入口补充中文描述，供屏幕阅读器识别。
