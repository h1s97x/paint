# Changelog

All notable changes to Paint will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

## [0.0.5] - 2027-01-01

版本号由 `0.0.4` 步进到 `0.0.5`（`VERSION_NAME=0.0.5`，`VERSION_CODE=5`），包名 / `applicationId` 未改动；本节汇总 `0.0.4` 之后的 CI 与覆盖率铺设，累计 JVM 单测 25 个测试类 254 项。

### Added

- CI 与覆盖率铺设：`.cnb.yml` 在 `main.push` 的 `build-and-test` 增加 `:app:koverXmlReportDebug` 与 `:app:koverVerifyDebug`，并新增 `main.pull_request` 的 `pull-request-check` 作业运行同样的单测、debug APK 构建、ktlint 与覆盖率校验（不引用密钥、不同步 GitHub）；`sync-to-github` 仍只在 `main.push` 执行；`app/build.gradle.kts` 为 `debug` 变体配置 Kover `verify` 规则 `minBound(25)`（当前行覆盖率基线 29.16%，1125 / 3858 行，留约 4.2 个百分点余量）；README 新增「CI 与覆盖率」章节，CHANGELOG / TODO / `docs/ENGINEERING.md` 同步说明。

## [0.0.4] - 2026-12-31

版本号由 `0.0.3` 步进到 `0.0.4`（`VERSION_NAME=0.0.4`，`VERSION_CODE=4`），包名 / `applicationId` 未改动；本节汇总 `0.0.3` 之后的改动，累计 JVM 单测 25 个测试类 254 项。

### Added

- 画布顺时针旋转 90°：`CanvasRatio.rotated` 宽高互换（超出合法范围保留原比例），`CanvasSpec.rotateClockwise` 把已有笔画坐标与逐点宽度重映射到新比例并保留元数据，`PaintSession.rotateClockwise` 可撤销（空白且无历史时只更新画布状态，1:1 空白无变化返回 false）；`PaintViewModel.rotateCanvas` 用 `Bitmap.createBitmap(..., Matrix().postRotate(90f), true)` 旋转底图并生成新底图 id、持久化画布比例与草稿并递增 `viewRevision`；画布视图在旋转后复位；「外观与画布设置」弹窗新增「顺时针旋转 90°」按钮，帮助文案同步说明；新增 `CanvasRotationTest` 10 项与 `PaintViewModelTest` 3 项。
- 形状工具：`PaintTool` 新增 `LINE` / `RECTANGLE` / `ELLIPSE`（`isShape`、`SHAPES`、`fromName`），`PaintSession` 对形状笔画只保留起止两点、不做距离去抖、不参与速度变宽；`StrokeGeometry` 新增 `CubicTo` / `Close` 指令及直线 / 矩形 / 椭圆路径（反向拖拽归一化、单点或起止重合退化为圆点、椭圆水平 / 垂直拖拽退化为直线），`DrawingCanvas` 与 `DrawingRenderer` 同步支持新指令；草稿升级 `paint-draft-v5`（形状标识 `L` / `R` / `O`，只允许 1–2 点且不带逐点宽度块），兼容读取 v1–v4 且 v4 及更早格式拒绝形状标识；`PaintA11y` 补充形状中文名；工具面板新增「形状」下拉菜单（图标与当前形状高亮，画笔 / 橡皮 / 形状位于可横向滚动的分段条，窄屏不挤压撤销 / 重做 / 清空按钮）；帮助文案说明形状用法；新增 `ShapeToolsTest` 14 项。
- 导出 WebP 格式：`ExportFormat` 新增 `WEBP`（扩展名 `webp`、MIME `image/webp`、不透明）与 `usesQuality` 属性；`DrawingRenderer.encodeWebp` 复用质量档位（Android 11 及以上使用 `WEBP_LOSSY`，Android 8–10 回退旧版 `WEBP` 有损编码），`encode` 按格式分发；导出弹窗增加「WebP · 纸面底色」选项与说明、质量区标题随格式切换为「WebP 质量」并补充纸面合成说明；设置持久化、文件名与 MIME 自动支持 WebP；补充 `ExportOptionsTest`、`ExportNamingTest`、`SettingsCodecTest` 与 `PaintViewModelTest` 用例（本轮单测共新增 29 项）。

### Fixed

- 消除 `PaintViewModelTest` 导出失败用例的竞态：后台渲染很快失败时瞬时 `busy` 断言可能偶发失败，改为等待最终失败状态。

## [0.0.3] - 2026-12-31

版本号由 `0.0.2` 步进到 `0.0.3`（`VERSION_NAME=0.0.3`，`VERSION_CODE=3`），包名 / `applicationId` 未改动；本节汇总 `0.0.2` 之后的改动。

### Added

- 已保存颜色支持在底部色板托盘中长按删除：`Modifier.pressable` 增加 `onLongClick`（改用 `combinedClickable`，长按播放确认档触感并可带读屏长按提示），`ColorSwatch` 增加可选长按回调与提示；「已保存」色块长按即从自定义调色板移除（与取色弹窗内垃圾桶等效），帮助文案同步说明。
- 笔画几何统一抽取：新增纯 Kotlin `StrokeGeometry`（单点圆点半径、速度变宽逐段线宽、等宽中点二次贝塞尔路径指令），`DrawingCanvas` 与 `DrawingRenderer` 共用同一套几何；新增 `StrokeGeometryTest` 9 项单测，累计 JVM 单测 23 个测试类 225 项。

## [0.0.2] - 2026-12-31

版本号由 `0.0.1` 步进到 `0.0.2`（`VERSION_NAME=0.0.2`，`VERSION_CODE=2`），包名 / `applicationId` 未改动；本节汇总 `0.0.1` 之后的全部改动。

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- ZenKit v2 统一画图图标：工程初始化时图标包尚未包含 `paint`，先以占位自适应图标过渡；`zenkit-app-icons-v2`（v2.1）补全 `paint` 资产后替换为正式图标——`paint-background.png` / `paint-foreground.png` 作为自适应前后景（`mipmap-xxxhdpi`），`paint.png` 缩放为 mdpi / hdpi / xhdpi / xxhdpi / xxxhdpi 五档 `ic_launcher.png` 与传统圆角兜底 `ic_launcher_round.png`，`mipmap-anydpi-v26` 引用 `@mipmap/ic_launcher_background` 与 `@mipmap/ic_launcher_foreground`。
- 纯 Kotlin 领域层与单元测试：固定逻辑画布（1080×1440，3:4）、笔画与橡皮擦模型、`PaintSession`（画笔参数、采样去抖与边界夹取、撤销 / 重做、可撤销清空与底图切换、历史上限与底图引用追踪）、`BrushSizes`、`ColorPalette` / `ColorMath`（HSV 互转、亮度判断、十六进制解析）、`ImageFit`（底图等比居中）、`ExportNaming`、`ThemeMode` / `SettingsCodec`、`PermissionPolicy`，附 7 个测试类共 49 项 JVM 单测。
- 数据层：`BackgroundLoader`（相册选图解码并等比缩小到画布量级，Android 9+ 用 `ImageDecoder` 处理 EXIF 方向，Android 8.x 用 `BitmapFactory` 两段采样）、`DrawingRenderer`（1080×1440 白纸 + 底图等比居中 + 独立透明笔画图层，橡皮擦以 `PorterDuff.Mode.CLEAR` 镂空，路径平滑与预览一致）、`PaintingExporter`（Android 10+ 走 MediaStore `RELATIVE_PATH` + `IS_PENDING` 写入 `Pictures/画图`，Android 8/9 走旧版文件 + `DATA` 列并处理重名；分享文件写入缓存 `share/` 目录并经 FileProvider 授权，自动清理 24 小时前旧文件）、`PaintSettingsStore`（外观模式 SharedPreferences 持久化）、`AppContainer` 手动依赖容器。
- 画图界面与交互：Compose 双图层画布（纸面层含白纸与等比居中底图，笔画层独立离屏渲染，橡皮擦镂空露出底图；触摸坐标按视图尺寸映射到 1080×1440 逻辑画布）；顶栏提供相册底图（已设置时可更换 / 移除）、保存到相册、分享、外观设置；底部工具面板提供画笔 / 橡皮切换、撤销 / 重做、带确认弹窗的清空、13 色预设色板与 HSV 三通道自定义取色、笔宽滑杆与实时预览圆点；外观支持跟随系统 / 浅色 / 深色并同步状态栏与导航栏图标明暗；Android 8/9 保存前按需申请旧版存储权限；处理中遮罩与结果 / 失败提示条；手写矢量图标集（`PaintIcons`）与 `PaintTheme`（基于 `ZenKitTheme` 的明暗调色板）。
- 视觉动效：`PaintMotion` 统一时长（140 / 240 / 360ms）、标准缓动与两级弹簧；图标按钮按下缩放回弹；画笔 / 橡皮分段切换底色与文字颜色平滑过渡；色块选中圆环弹出渐显、色块轻微放大，自定义取色入口同款选中反馈；取色弹窗预览色块随滑杆短缓动跟随；笔宽预览圆点平滑跟随滑杆；画布空白提示首笔落下淡出、清空 / 撤销回空时淡入并轻弹；处理中遮罩淡入淡出。
- 无障碍：画布、预设色块与自定义取色入口补充中文描述，供屏幕阅读器识别。
- ColorOS 风格视觉体系升级：重构 `PaintTheme` 为分层明暗调色板（背景上下渐变、表面 / 次级表面、危险色与危险浅底、提示条反色槽位），补齐 10 档圆角（提示片 50、底部面板上沿 28、弹窗 26、卡片 24、托盘 22、菜单 18、控件 16、画布 20、圆形）与完整字阶（标题 23–32sp 粗体、正文 12–16sp、标签 11–14sp），并把画图调色板映射到 Material3 `ColorScheme`，让 Slider、RadioButton、AlertDialog 等组件跟随同一套层次；`PaintMotion` 更新为 150 / 260 / 420 / 520ms 与标准 / 入场 / 退场缓动、按压 / 选中两级弹簧及 36ms 错峰步长。
- 通用组件与交互升级：`Modifier.pressable` 统一按压弹簧回弹（0.86–0.96 缩放）、水波纹与触感反馈；`RevealOnEnter` 为顶栏、画布、底部面板与色块提供错峰淡入上浮入场；图标按钮、画笔 / 橡皮分段按钮、色块（选中圆环 + 勾选标记）、自定义取色入口与笔宽预览重做；新增 `PaintSnackbarHost`、`PaintEmptyState`、`PaintLoadingOverlay` 与统一 `PaintDialogAction` 弹窗按钮；触感按 `PaintHaptic`（TICK / CLICK / CONFIRM）分档，Android 11+ 使用 `CLOCK_TICK` / `CONTEXT_CLICK` / `CONFIRM`，更低版本回退到 `CONTEXT_CLICK`，异常静默忽略。
- 画图主界面与弹窗升级：根背景改为明暗上下渐变，顶栏右侧操作收进圆角悬浮停靠条，画布加 20dp 圆角、描边与抬升阴影，底部面板改为 28dp 上沿抽屉并带抓手；自定义颜色、清空确认、底图与外观弹窗统一 26dp 圆角、圆形图标徽标与主 / 次 / 危险按钮层次，外观选项行带选中底色、描边与单选反馈；新增启动窗明暗背景资源（浅色 `values/colors.xml` #F7F8FA、深色 `values-night/colors.xml` #12141A），避免冷启动闪白或闪黑。
- 画作草稿自动保存与恢复：新增 `DraftCodec`（纯 Kotlin，版本头 `paint-draft-v1`，记录笔画、工具、颜色、宽度、坐标与底图标识，拒绝损坏 / 非有限数 / 超限数据）与 `DraftStore`（应用私有目录原子写入，底图单独存 PNG）；`PaintSession.restoreDraft` 替换文档并清空撤销 / 重做历史；`PaintViewModel` 在每次笔画结束、撤销 / 重做、清空、底图变更后按版本号去重串行落盘，启动时自动恢复草稿并提示「已恢复上次画作」，清空画布即清除草稿文件；新增 `DraftCodecTest` 10 项与 `PaintSessionTest` 2 项单测，JVM 单测合计 8 个测试类 61 项。
- 设置持久化扩展：`PaintSettings` / `SettingsCodec` 增加画笔工具、颜色、粗细与 `helpSeen` 字段，`PaintSettingsStore` 与 `PaintViewModel` 在启动时恢复上次工具 / 颜色 / 粗细并在切换时落盘，新增 `PaintTool.fromName` 与对应单测。
- 纸面风格：新增 `PaperStyle`（白纸 / 米黄纸 / 深色纸）与 `PaperStyleTest`，外观弹窗增加纸面选择区，画布预览、空态提示与 `DrawingRenderer` 导出统一使用所选纸面底色。
- 底图 EXIF 方向兼容：新增纯 Kotlin `ExifOrientation`（8 种方向、尺寸交换与角点变换）与 `ExifOrientationTest`；`BackgroundLoader` 在 Android 8.x 的 `BitmapFactory` 分支读取 `ExifInterface` 方向并用 `Matrix` 旋正 / 镜像照片，Android 9+ 继续走 `ImageDecoder`。
- 导出格式与尺寸选项：新增 `ExportFormat`（PNG / 透明 PNG / JPG）、`ExportOptions`（宽度 360–2160，预设 720 / 1080 / 1440 / 2160 四档并保持 3:4 高度）与 `ExportOptionsTest`；保存前弹出 `ExportDialog` 选择格式与尺寸，`DrawingRenderer` 支持按目标尺寸缩放渲染、按格式编码 PNG / JPG，`PaintingExporter` 使用所选 MIME 写入相册，分享文件名与 MIME 跟随格式。
- 应用内使用帮助：顶栏新增问号帮助按钮与 `HelpDialog`（画图、工具与颜色、底图与草稿、撤销与保存、外观与纸面五节）；设置新增 `helpSeen`，首次启动自动弹出一次，关闭后不再自动弹出，可随时再次打开。
- 无障碍语义补全：新增 `PaintA11y` 与 `PaintA11yTest`，画布补充 `stateDescription`（纸面、笔画数、底图、当前工具 / 颜色 / 笔宽），预设色块与自定义色块补充中文颜色名与选中态，取色 HSV 滑杆与笔宽滑杆补充名称与当前值描述。
- 横屏 / 平板宽屏自适应：移除 `MainActivity` 竖屏锁定，新增 `LayoutPolicy`（600dp 宽屏断点、侧栏宽度上限 42%、画布 3:4 等比约束）与 `LayoutPolicyTest`；`PaintScreen` 在宽屏切换为左侧画布 + 右侧工具面板，窄屏保持底部面板，`PaintApp` 同步收窄宽屏提示条底部留白。
- 草稿历史持久化（`paint-draft-v2`）：新增 `PaintSnapshot`，`PaintSession` 提供 `snapshot()` / `restoreSnapshot()` 保留撤销 / 重做历史并取消未提交笔画；`DraftCodec` 新增 `encodeSnapshot` / `decodeSnapshot`（共享笔画去重表 + 各快照索引，兼容读取 v1 草稿，逐项校验索引、底图标识、数量与历史深度，畸形数据整体丢弃）；`DraftStore` 改为按底图 id 分文件存储 PNG 并清理未引用文件（兼容旧式单底图文件），缺失或损坏的底图仅移除引用并保留笔画；`PaintViewModel` 草稿恢复与保存改为整份会话快照，清空画布仍清除草稿；撤销 / 重做目标栈统一按 100 步上限截断。
- 配置重建状态保留：`PaintScreen` 各弹窗开关、Android 8 / 9 待授权导出规格，以及 `ExportDialog` 的格式 / 尺寸选择与 `ColorPickerDialog` 的 HSV 数值改用 `rememberSaveable`，旋转屏幕 / 分屏 / 主题重建后弹窗与已选状态不丢失，权限弹窗期间重建也会按原规格继续保存。
- 新增 `DraftSnapshotTest` 15 项单测（快照往返、笔画去重、v1 兼容、CRLF、畸形数据、历史栈截断与恢复后继续编辑）；健壮性轮次补充 10 项单测（非有限输入、设置畸形段、清空竞态与多点文件名去重）；本轮累计 JVM 单测 14 个测试类共 114 项。
- 帮助弹窗手势演示动画：顶部新增循环播放的落笔轨迹演示，指尖圆点跟随 S 形曲线前进并保留静态引导线，附中文手势说明与读屏描述。
- 自定义画布比例：新增 `CanvasRatio`（预设 3:4 / 4:3 / 1:1 / 9:16 / 16:9，自定义 1–99 整数边长并在约分后限制在 1:2 到 2:1，非法输入返回空）与 `CanvasSpec.heightFor` / `fitMapping` / `remap`；画布比例成为 `DrawingDocument` 内容的一部分，`PaintSession.setCanvasRatio` 对已有画作等比居中缩放且可撤销、空白画布切换不产生历史、清空保留比例；`PaintSettings` / `SettingsCodec` / `PaintSettingsStore` 与 `PaintViewModel` 持久化并恢复比例；草稿升级 `paint-draft-v3`，每个历史快照文档行携带约分后的比例宽高并兼容读取 v1 / v2；`DrawingCanvas`、`PaintScreen`、`LayoutPolicy`、`DrawingRenderer` 与 `ExportOptions` 统一按当前比例计算显示与导出尺寸（`PaintViewModel.export` 始终以文档比例覆盖导出规格）；「外观与画布设置」弹窗新增比例预设与自定义宽高输入校验，「保存到相册」弹窗显示当前比例与对应高度，帮助文案同步更新。
- 提高撤销 / 重做上限：`PaintSession.DEFAULT_MAX_HISTORY` 由 100 步提高到 200 步，`DraftCodec` 历史上限自动跟随该常量；快照共享不可变笔画对象，200 步主要增加引用列表开销，内存可控；UI 帮助同步说明最多 200 步。
- 单测补充：新增 `CanvasRatioTest` 10 项，并扩充 `DraftSnapshotTest` 4 项、`PaintSessionTest` 5 项、`ExportOptionsTest` 2 项、`LayoutPolicyTest` 1 项、`SettingsCodecTest` 1 项、`PaintViewModelTest` 3 项，覆盖比例校验与约分、等比适配与笔宽重采样、切换比例撤销 / 清空保留、v1 / v2 兼容与 v3 畸形数据拒绝、多比例导出高度与布局约束、设置与草稿比例恢复及 200 步历史上限；本轮累计 JVM 单测 16 个测试类共 152 项全部通过，`:app:ktlintCheck` 0 告警。
- 调色板增强：`ColorPalette` 新增最近使用颜色与自定义保存颜色规则（统一不透明、去重、最近 / 自定义上限 8 与 12、删除与截断）；`PaintSettings` / `SettingsCodec` / `PaintSettingsStore` 持久化最近与自定义颜色并容错跳过畸形项；`PaintViewModel` 在选色时记录最近颜色、提供保存 / 删除自定义颜色并在 `PaintUiState` 发布；底部色板托盘新增「最近」与「已保存」分组，取色弹窗可保存当前颜色并可点垃圾桶删除已保存颜色，帮助与无障碍描述同步更新。
- 导出选项增强：新增 `JpegQuality` 质量档位（低 70% / 标准 85% / 高 95%，默认标准）并加入 `ExportOptions`；`DrawingRenderer.encode` 按所选档位调用 JPEG 编码（PNG 保持无损）；`PaintSettings` / `SettingsCodec` / `PaintSettingsStore` 记住上次导出格式、尺寸与 JPEG 质量，`PaintViewModel` 在保存到相册时记录选择并在 `PaintUiState` 发布，`ExportDialog` 以记住的选项为初值并新增 JPEG 质量档位选择，Android 8/9 权限挂起规格补齐质量字段；分享仍固定 PNG 且不覆盖上次保存选择。
- 单测补充：新增 `PaletteColorsTest` 6 项，并扩充 `SettingsCodecTest` 5 项、`ExportOptionsTest` 2 项、`PaintViewModelTest` 5 项，覆盖最近颜色去重 / 置顶 / 上限、自定义颜色添加 / 去重 / 删除 / 截断、调色板与导出设置编解码容错、JPEG 质量档位与导出规格、选色记录与自定义颜色持久化、保存记住导出选择且分享不覆盖；累计 JVM 单测 17 个测试类共 170 项全部通过，`:app:ktlintCheck` 0 告警。
- 画布手势：新增 `CanvasTransform`（倍数限制在 1–8、偏移夹取使画布始终盖住视图、以焦点为中心的缩放、视图坐标 → 逻辑坐标映射，非有限输入回退安全值）；`DrawingCanvas` 在第二根手指按下时取消正在绘制的一笔并转入双指缩放 / 平移，手势期间不落笔、全部手指抬起后恢复单指绘制，单指绘制行为不变；`PaintScreen` 保存视图变换并在缩放 / 平移后显示「复位视图」按钮，切换画布比例自动复位，视图变换不进入文档与草稿。
- 速度变宽笔迹：新增 `StrokeDynamics` 与 `StrokeSpeedTracker`，按触摸事件时间戳估算运笔速度（慢笔最粗 1.3 倍、快笔最细 0.5 倍）并做指数平滑，缺时间戳或时间未前进时保持当前宽度；`Stroke` 新增可选逐点宽度 `widths`（缺省等宽，兼容旧笔画与旧草稿），`PaintSession.startStroke` / `extendStroke` 接受时间戳，`DrawingCanvas` 与 `DrawingRenderer` 对变宽笔画逐段绘制圆头线段，`CanvasSpec.remap` 按比例重采样逐点宽度，画笔与橡皮同样生效；草稿升级 `paint-draft-v4`，为变宽笔画追加宽度块并兼容读取 v3 / v2 / v1，畸形宽度块按损坏处理。
- 撤销历史分块存储：新增 `ChunkedStrokes`（每块 32 笔的不可变分块列表，追加时共享已满的块、只复制尾块），`PaintSession.finishStroke` 与 `CanvasSpec.remap` 提交分块笔画列表；撤销 / 重做步数上限、快照与草稿语义、列表内容 / 相等性 / 哈希保持不变。
- 无障碍画布摘要朗读画布比例：`PaintA11y` 新增 `ratioLabel`，`canvasSummary` 增加 `canvasRatio` 参数并在纸面之后朗读「画布比例 W:H」，`PaintScreen` 传入当前文档的画布比例。
- 单测补充：新增 `CanvasTransformTest` 9 项、`StrokeDynamicsTest` 8 项、`StrokeVelocityWidthTest` 9 项、`ChunkedStrokesTest` 8 项、`SessionHistoryStorageTest` 5 项，并扩充 `DraftCodecTest` 1 项、`DraftSnapshotTest` 5 项、`PaintA11yTest` 1 项，覆盖手势倍数与边界、速度系数与平滑、逐点宽度往返与旧格式兼容、分块追加与共享、历史上限与撤销重做行为；累计 JVM 单测 22 个测试类共 216 项全部通过，`:app:ktlintCheck` 0 告警。

### Fixed

- Android 8.x 横拍 / 镜像底图不再以未旋转方向显示（读取 EXIF 方向后旋正）。
- 深色主题下可选用深色纸面或米黄纸面，不再强制白纸；导出支持透明 PNG 与 JPG，不再局限于 1080×1440 白底 PNG。
- 旋转屏幕 / 分屏等配置重建不再关闭已打开的弹窗或丢失导出格式 / 尺寸、取色滑杆与待授权导出规格。
- 非有限数值输入不再导致异常或错位：HSV 取色通道（NaN / Infinity）、笔宽分率、布局约束、底图目标尺寸与落笔 / 拖动坐标均安全兜底，设置中的 NaN / Infinity 笔宽回退默认值或上下限。
- 草稿文件超过 8 MB 时按损坏处理直接忽略，清理 / 裁剪底图时一并删除残留的 `.tmp` 临时文件，避免无效草稿拖慢启动或占用空间。
- 导出、分享与 Android 8/9 旧版相册写入失败时删除未完成文件，不再在缓存或相册目录留下残缺文件。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。
