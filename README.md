# ZenKit 画图（ZenKit Paint）

面向国内使用习惯的 Android 原生画图 / 涂鸦应用，全简体中文界面，纯本地运行：不申请网络权限、无账号、无云同步、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP（1.0.0）**。JVM 单元测试 49 项全部通过，`:app:assembleDebug` 构建成功；已接入 `zenkit-app-icons-v2`（v2.1）的 ZenKit 统一画图图标。模拟器实测已验项与未验项见下方「验证与测试」。

## 功能（MVP，对标 ColorOS 17 系统画图）

- **自由画布**：固定 3:4 逻辑画布（1080×1440），触摸坐标按视图尺寸等比映射；笔迹用相邻点中点二次贝塞尔平滑，单点落笔也会留下圆点；采样去抖（相邻点距离小于 1.5 逻辑像素丢弃）并夹取到画布边界。
- **画笔与橡皮**：底部胶囊分段切换；橡皮擦尺寸按同档笔宽的 2.5 倍放大（上限 120），在独立笔画图层上以 `Clear` 混合镂空，擦掉的是笔画而不是覆盖白色，底图会清晰露出。
- **调色板与颜色选择**：13 个常用预设色（墨黑、深灰、白、朱红、暖橙、明黄、草绿、青绿、湖蓝、靛蓝、紫罗兰、桃粉、棕褐）；彩虹环「自定义」入口打开 HSV 三通道滑杆弹窗，实时预览色块与十六进制值，确定后自动切回画笔。
- **笔粗细**：滑杆映射 4–48 逻辑像素，旁边有实时预览圆点（橡皮状态显示为空心圈）；画笔与橡皮各自记住上次宽度。
- **撤销 / 重做**：基于不可变文档快照的历史栈，最多 100 步；清空、设置 / 移除底图均可撤销；新操作会清空重做栈；撤销 / 重做按钮按可用状态置灰。
- **清空确认**：清空按钮在画布有内容时可用，点击弹出确认框，说明将清除笔画与底图且可撤销，确认按钮为危险色。
- **从相册选底图**：系统 Photo Picker 选图（无需读取媒体权限），解码后等比缩小到画布量级、等比居中裁剪铺入画布，之后可继续在上面画；已设置底图时顶栏底图按钮改为弹出「更换底图 / 移除底图 / 取消」。
- **导出 PNG 到相册**：把纸面（白底 + 等比居中底图）与笔画图层合成为 1080×1440 PNG；Android 10+ 通过 MediaStore 写入 `Pictures/画图`（`RELATIVE_PATH` + `IS_PENDING`，失败回滚删除），Android 8 / 9 写入公共目录并插入 `DATA` 列、自动处理重名。
- **分享**：渲染同一张 PNG 到缓存 `share/` 目录，经 FileProvider 授权后用系统分享面板发送，并自动清理 24 小时前的旧分享文件。
- **深色模式**：外观支持跟随系统 / 浅色 / 深色三态并持久化；状态栏与导航栏图标明暗随页内主题同步；画布纸面始终为白纸，保证作品颜色不被主题改变。
- **视觉与反馈**：详见下方「动效与反馈」。

## 动效与反馈

`PaintMotion` 统一时长（140 / 240 / 360ms）、标准缓动与两级弹簧：

- 图标按钮按下缩小回弹；画笔 / 橡皮分段底色与文字颜色平滑过渡。
- 预设色块与自定义取色入口选中时圆环弹出渐显、色块轻微放大。
- 取色弹窗预览色块、底部笔宽预览圆点随滑杆短缓动跟随。
- 空白画布提示在首笔落下时淡出，清空 / 撤销回到空画布时淡入并轻弹。
- 导出 / 选图处理中遮罩淡入淡出，显示期间拦截触摸；保存与失败结果通过提示条反馈。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，Java 17 兼容，JDK 22 构建
- minSdk 26 / targetSdk 36 / compileSdk 36
- 共享设计系统：`com.zenkit:common`（不修改共享库，通过 `-PzenkitCommonPath` 以组合构建引用本地源码）
- 依赖原则：仅 activity-compose / foundation / material3 / lifecycle 与 `zenkit-common`，未引入 Coil、Room/KSP、material-icons 等三方库；图标全部手写 `ImageVector`

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/paint/
  domain/     纯 Kotlin 业务逻辑（无 Android 依赖，可 JVM 单测）：
              CanvasSpec（固定画布尺寸）、Stroke / PaintTool / StrokePoint、BrushSizes、
              ColorPalette / ColorMath（HSV 互转、亮度、十六进制）、ImageFit（等比居中）、
              DrawingDocument、PaintSession（绘制、历史、撤销 / 重做、清空、底图引用）、
              PaintSettings / ThemeMode / SettingsCodec、ExportNaming、PermissionPolicy
  data/       BackgroundLoader（相册图解码与采样）、DrawingRenderer（1080×1440 PNG 渲染编码）、
              PaintingExporter（MediaStore 保存、FileProvider 分享文件）、PaintSettingsStore、
              AppContainer
  ui/         PaintViewModel + PaintUiState、PaintApp、PaintScreen、DrawingCanvas（双图层画布与手势）、
              PaintDialogs（取色 / 清空确认 / 底图 / 外观）、
              ui/components/ PaintIcons（手写矢量图标）、PaintComponents（按钮、分段、色块、笔宽预览）
              ui/theme/ PaintTheme（调色板、形状、字体）、PaintMotion（动效令牌）
  MainActivity.kt / PaintApplication.kt
app/src/test/java/com/zenkit/paint/domain/
  PaintSessionTest、ColorMathTest、BrushSizesTest、ImageFitTest、ExportNamingTest、
  SettingsCodecTest、PermissionPolicyTest（共 49 项 JVM 单测）
```

设计要点：

- `domain/` 不依赖 Android；`PaintSession` 用不可变 `DrawingDocument(strokes, backgroundId)` 快照记录状态，撤销 / 重做只是移动快照引用，测试可直接验证每一步行为。
- 底图位图保存在 `PaintViewModel` 的内存表里，id 进入 `DrawingDocument`；历史快照只引用 id，`referencedBackgroundIds()` 用于在撤销 / 重做 / 清空后裁掉不再被任何快照引用的位图。
- 预览与导出共用同一套路径规则：单点画圆、两点连线、三点及以上用相邻点中点二次贝塞尔衔接，线帽与拐角均为圆角，宽度与坐标按各自画布缩放，因此所见即所得。
- 橡皮擦不改颜色、不覆盖白色：预览在带 `CompositingStrategy.Offscreen` 的独立笔画 `Canvas` 上用 `BlendMode.Clear`；导出在独立透明位图上用 `PorterDuff.Mode.CLEAR` 绘制后再与纸面图层合成。
- 主题：`ZenKitTheme` 之外由 `PaintTheme` 提供 `PaintPalette`（背景、表面、次表面、文字、次文字、强调橙、柔和强调、危险色、发丝线、遮罩）并通过 `CompositionLocal` 下发。
- 选图不申请媒体读取权限：系统 Photo Picker 只把用户选中的那张图以 Uri 交给应用；仅 Android 8 / 9 保存到公共相册目录前按需申请 `WRITE_EXTERNAL_STORAGE`。

## 构建与测试

环境要求：JDK 17+（本机使用 JDK 22）、Android SDK（compileSdk 36）。本机离线开发，需要本地 `zenkit-common` 源码：

```bash
# 单元测试
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

- 联网环境下可去掉 `-PzenkitCommonPath`（`settings.gradle.kts` 在未传入时直接从仓库解析 `com.zenkit:common`），或加 `--offline` 离线构建。
- C 盘紧张时可指定 `GRADLE_USER_HOME=F:/gradle` 复用已有依赖缓存。

## 验证与测试

- **JVM 单测**：`domain/` 7 个测试类共 49 项全部通过（`app/build/test-results/testDebugUnitTest/`）。
- **构建**：`:app:assembleDebug` 成功，产物 `app/build/outputs/apk/debug/app-debug.apk`（约 10.5 MB）。
- **模拟器实测（API 36，1080×2400，`com.zenkit.paint` debug 包）已确认：**
  - `adb install -r` 安装成功，冷启动进入主界面，进程存活，无崩溃。
  - 中文界面渲染：顶栏（画图、相册底图、保存、分享、外观）、3:4 白色画布与空白提示「在画布上拖动即可开始画图」、底部工具面板（画笔 / 橡皮、撤销 / 重做 / 清空、色板、粗细滑杆）；深色与浅色跟随系统两种主题均实际渲染（截图观察）。
  - UI 层级（`uiautomator dump`）包含全部中文标签与描述：画图画布、预设颜色 #RRGGBB（13 色）、从相册选底图、保存到相册、分享、外观设置、画笔、橡皮、撤销、重做、清空、粗细。
  - 自由画笔：连续画 4 笔均落在画布坐标内；橡皮：切到橡皮后选中态与空心预览圈正常，竖向擦除在笔画上形成镂空缺口、露出白纸。
  - 保存到相册：生成 `/sdcard/Pictures/画图/画图_20261229_004822.png`（29102 字节），MediaStore 记录 `relative_path=Pictures/画图/` 与文件一致。
  - 分享：缓存目录 `cache/share/` 生成 `画图_20261229_005210.png`（29102 字节）。
- **模拟器未能验证的项（环境受限，非代码问题）：**
  - 本轮共享模拟器上同时有其他任务在跑：另一个应用常驻的悬浮录屏小窗盖住了底部面板右半区（撤销 / 重做 / 清空、色板右半区、取色 / 外观按钮的落点），且其他应用（键盘、视频等）每隔数秒启动一次抢走输入焦点。
  - 因此以下项目未在模拟器上完成交互实测，仅由代码与 JVM 单测覆盖：色板选色与自定义 HSV 取色弹窗实际换色、笔宽滑杆拖动、撤销 / 重做 / 清空确认弹窗的界面流程、相册选底图（Photo Picker 选图后作底图继续画）、外观三态切换弹窗、系统分享面板弹出。

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `WRITE_EXTERNAL_STORAGE`（maxSdkVersion 28） | 仅 Android 8 / 9 保存 PNG 到公共相册目录时按需申请 |

APK 清单**不包含 `INTERNET` 权限**，没有其他业务权限；选底图走系统 Photo Picker，不需要媒体读取权限。

## 隐私说明

- 纯本地：不联网、无账号、无云同步、无 AI 能力、无第三方 SDK。
- 唯一写入本机的持久数据是一份 SharedPreferences（`paint_settings`：外观模式）；画作仅在用户主动点击保存时写入系统相册 `Pictures/画图`，分享临时文件只写入应用缓存目录并自动清理。
- 画布内容仅保存在内存中，退出应用不保留（见「已知限制与未完成项」）。

## 已知限制与未完成项

完整清单见 `TODO.md`，主要取舍与降级如下：

- 应用不做工程持久化：退出后画布内容、底图与历史不保留；没有草稿箱 / 多画布管理。
- 仅竖屏、固定 3:4 画布；不支持横屏、自定义比例、画布旋转或缩放平移。
- 只有自由画笔与橡皮：没有笔刷种类、透明度、压感、取色器吸管、填充、选区、文字、形状、图层。
- Android 8.x（API 26 / 27）底图解码不处理 EXIF 方向，横竖方向拍摄的照片可能显示为未旋转方向；Android 9+ 由 `ImageDecoder` 处理。
- 导出固定为 1080×1440 白底合成 PNG，不支持透明背景导出、JPG 或自定义尺寸。
- 深色模式下画布纸面仍为白纸（有意为之，保证作品颜色不被主题改变），未提供深色纸面。
- 数据层（`BackgroundLoader` / `DrawingRenderer` / `PaintingExporter`）未做 Robolectric 或仪器化测试，JVM 单测只覆盖 `domain/`。
- 未在真机上验证；API 36 模拟器只完成部分实测，未验项见「验证与测试」。

## 相关文档

- 变更记录：`CHANGELOG.md`
- 待办与已知降级：`TODO.md`
- 许可证：`LICENSE`（Apache-2.0）
