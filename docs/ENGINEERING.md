# 工程化基线（Paint）

更新于 2026-12-31。记录本仓 CI、测试、覆盖率与静态检查的现状，作为后续趋势对比的基线。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下沿用原有作业，并包含 `build-and-test` 与 `sync-to-github` 流水线。

- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（`settings.gradle.kts` 中 JitPack 仓库置于首位且仅匹配该 group，腾讯镜像排除该 group），流水线不克隆 `zenkit-common`。本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。

## 本地基线（2026-12-31）

- `:app:testDebugUnitTest`：25 个测试类、254 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck`（未运行 `gradlew --stop`）。

## 覆盖率（Kover）

- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件。
- 首次解析需要联网，之后可复用 Gradle 缓存；已验证与当前 Gradle `9.8.2` / Kotlin `2.4.21` / AGP `9.4.1` 兼容。
- 生成报告：

  ```bash
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  报告位置：`app/build/reports/kover/htmlDebug/index.html`、`app/build/reports/kover/reportDebug.xml`。报告任务会自动触发该构建变体的单元测试。
- 基线（2026-12-31，`:app` debug 变体，254 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
  | 行（LINE） | 1125 / 3858 | 29.16% |
  | 指令（INSTRUCTION） | 8485 / 35090 | 24.18% |
  | 分支（BRANCH） | 745 / 1918 | 38.84% |
  | 方法（METHOD） | 231 / 562 | 41.10% |
  | 类（CLASS） | 64 / 99 | 64.65% |

  上一版基线（2026-12-31 早先，225 项）：行 984 / 3558（27.66%）、指令 7558 / 32891（22.98%）、分支 674 / 1769（38.10%）、方法 213 / 524（40.65%）、类 62 / 97（63.92%）。再前一版（2026-12-31 更早，216 项）：行 953 / 3508（27.17%）、指令 7251 / 32298（22.45%）、分支 653 / 1733（37.68%）、方法 205 / 513（39.96%）、类 54 / 89（60.67%）。再前一版（2026-12-30，170 项）：行 824 / 3275（25.16%）、指令 6246 / 30169（20.70%）、分支 520 / 1490（34.90%）、方法 175 / 476（36.76%）、类 48 / 83（57.83%）。

- 本轮补充（2026-12-31，254 项）：新增 `CanvasRotationTest` 10 项（比例旋转、角点 / 中心重映射、宽度缩放、元数据保留、1:1 与 9:16 往返、会话空白与撤销重做、底图 id 替换），`ShapeToolsTest` 14 项（形状工具标志与 A11y 名称、直线 / 矩形归一化 / 椭圆四次三次贝塞尔与退化、单点与重合圆点、忽略逐点宽度、会话形状拖拽只留两端点且不参与速度变宽与去抖、边界夹取、v5 往返与旧格式拒绝、非法形状拒绝、v1 编码拒绝形状）；扩充 `PaintViewModelTest` 4 项（画布旋转状态 / 持久化 / 撤销、空白画布旋转、1:1 空白无操作、WebP 记住选择），`ExportOptionsTest` 1 项（WebP 扩展名 / MIME / 质量生效 / `usesQuality` 分组），`ExportNamingTest` 与 `SettingsCodecTest` 补充 WebP 断言。上一轮新增的 `StrokeGeometryTest` 9 项、`CanvasTransformTest` 9 项、`StrokeDynamicsTest` 8 项、`StrokeVelocityWidthTest` 9 项、`ChunkedStrokesTest` 8 项、`SessionHistoryStorageTest` 5 项，以及更早的 `PaletteColorsTest` 6 项、`CanvasRatioTest` 10 项与 `PaintViewModelTest`（引入 `kotlinx-coroutines-test` 与 `mockito-core` 测试依赖）继续保留。
- 说明：当前只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），统计范围包含 Compose UI、生成的 `BuildConfig` 等；本基线用于后续趋势对比，暂未配置 `koverVerify` 门禁阈值。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭 6 条换行类规则（`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`），其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：11 个文件的换行、枚举分号位置与 import 排序自动格式化，`PaintMotion` 6 个 `const val` 改为大写命名（如 `FAST`、`STAGGER_STEP`），无逻辑改动。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；已纳入 CNB 的 `build-and-test` 流水线。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。
