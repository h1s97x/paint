# 工程化基线（Paint）

更新于 2027-01-01。记录本仓 CI、测试、覆盖率与静态检查的现状，作为后续趋势对比的基线。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下包含 `build-and-test` 与 `sync-to-github`，在 `main.pull_request` 下包含 `pull-request-check`：

- `main.push`：`build-and-test` 运行单测、构建 debug APK、ktlint 检查、Kover XML 报告与覆盖率门槛验证；全部通过后由 `sync-to-github` 同步到 GitHub 同名仓库。
- `main.pull_request`：PR 创建、重新打开或源分支推送时触发 `pull-request-check`，运行同样的单测、构建、ktlint 与覆盖率检查；不引用密钥仓库、不同步 GitHub。
- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（`settings.gradle.kts` 中 JitPack 仓库置于首位且仅匹配该 group，腾讯镜像排除该 group），流水线不克隆 `zenkit-common`。本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令（`build-and-test` 与 `pull-request-check` 相同）：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。

## 本地基线（2027-01-01，0.0.5）

- `:app:testDebugUnitTest`：25 个测试类、254 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`（10,796,548 字节）。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- `:app:koverXmlReportDebug`：生成 XML 与 HTML 报告，基线见下。
- `:app:koverVerifyDebug`：通过行覆盖率不低于 25% 的门槛校验（已本地验证门槛调至 99 时任务报 `Rule violated: lines covered percentage is 29.160200, but expected minimum is 99` 并失败，随后恢复 25）。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck :app:koverXmlReportDebug :app:koverVerifyDebug`（本地源码联调追加 `-PzenkitCommonPath=<zenkit-common 目录>`；未运行 `gradlew --stop`）。

## 覆盖率（Kover）

- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件。
- 首次解析需要联网，之后可复用 Gradle 缓存；已验证与当前 Gradle `9.8.2` / Kotlin `2.4.21` / AGP `9.4.1` 兼容。
- 最低门槛：`app/build.gradle.kts` 中为 `debug` 变体配置 Kover `verify` 规则 `minBound(25)`（默认 `CoverageUnit.LINE`、`AggregationType.COVERED_PERCENTAGE`），即 `:app` debug 变体行覆盖率不得低于 25%；低于门槛时 `:app:koverVerifyDebug` 失败。该任务已纳入 CNB 的 `main.push` 与 `main.pull_request` 流水线。
- 生成报告：

  ```bash
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  报告位置：`app/build/reports/kover/htmlDebug/index.html`、`app/build/reports/kover/reportDebug.xml`（JaCoCo 兼容格式）。报告任务会自动触发该构建变体的单元测试。
- 基线（2027-01-01，`:app` debug 变体，254 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
  | 行（LINE） | 1125 / 3858 | 29.16% |
  | 指令（INSTRUCTION） | 8485 / 35090 | 24.18% |
  | 分支（BRANCH） | 746 / 1918 | 38.89% |
  | 方法（METHOD） | 231 / 562 | 41.10% |
  | 类（CLASS） | 64 / 99 | 64.65% |

  上一版基线（2026-12-31 早先，254 项，分支按旧报告 745 / 1918）：行 1125 / 3858（29.16%）、指令 8485 / 35090（24.18%）、分支 38.84%、方法 231 / 562（41.10%）、类 64 / 99（64.65%）。再前一版（2026-12-31 更早，225 项）：行 984 / 3558（27.66%）、指令 7558 / 32891（22.98%）、分支 674 / 1769（38.10%）、方法 213 / 524（40.65%）、类 62 / 97（63.92%）。再前一版（2026-12-31 更早，216 项）：行 953 / 3508（27.17%）、指令 7251 / 32298（22.45%）、分支 653 / 1733（37.68%）、方法 205 / 513（39.96%）、类 54 / 89（60.67%）。再前一版（2026-12-30，170 项）：行 824 / 3275（25.16%）、指令 6246 / 30169（20.70%）、分支 520 / 1490（34.90%）、方法 175 / 476（36.76%）、类 48 / 83（57.83%）。

- 本轮补充（2027-01-01，CI 与覆盖率铺设，254 项未新增测试）：`app/build.gradle.kts` 增加 `kover { reports { variant("debug") { verify { rule { minBound(25) } } } } }` 行覆盖率门槛；`.cnb.yml` 的 `build-and-test` 与新增 `pull-request-check` 均执行五项 Gradle 任务。上一轮（2026-12-31，254 项）新增 `CanvasRotationTest` 10 项、`ShapeToolsTest` 14 项并扩充 `PaintViewModelTest` 4 项、`ExportOptionsTest` 1 项、`ExportNamingTest` 与 `SettingsCodecTest` 补充 WebP 断言；此前 `StrokeGeometryTest` 9 项、`CanvasTransformTest` 9 项、`StrokeDynamicsTest` 8 项、`StrokeVelocityWidthTest` 9 项、`ChunkedStrokesTest` 8 项、`SessionHistoryStorageTest` 5 项、`PaletteColorsTest` 6 项、`CanvasRatioTest` 10 项与 `PaintViewModelTest`（引入 `kotlinx-coroutines-test` 与 `mockito-core` 测试依赖）继续保留。
- 说明：当前只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），统计范围包含 Compose UI、依赖 `Context` / `Bitmap` 的数据层实现与 `BuildConfig` 等。行覆盖率门槛 25% 按当前 29.16% 基线设置，留出约 4.2 个百分点波动余量，用于防止覆盖率回退；剩余未覆盖行主要集中在 Compose 界面（`ui` 13.1%、`ui/components` 与 `ui/theme` 0%）、依赖 `Context` / `Bitmap` 的数据层实现（`data` 1.9%）与根包装配代码（`paint` 0%，含 `MainActivity` / `BuildConfig` 等），纯 JVM 单测无法触达；纯逻辑的 `domain` 包覆盖率为 99.5%（870 / 874 行）。如需继续提升需引入 Robolectric 或仪器化测试。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭 6 条换行类规则（`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`），其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：11 个文件的换行、枚举分号位置与 import 排序自动格式化，`PaintMotion` 6 个 `const val` 改为大写命名（如 `FAST`、`STAGGER_STEP`），无逻辑改动。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；`build-and-test` 与 `pull-request-check` 均已纳入。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。
