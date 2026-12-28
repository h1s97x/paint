# Changelog

All notable changes to ZenKit Paint will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- 占位自适应图标：`zenkit-app-icons`（v1 / v2）均未包含 `paint` 资产，按 ZenKit 图标规范先绘制青蓝渐变底 + 白色画笔与颜料滴矢量图标，接入 anydpi-v26（含 round 变体），待正式资产产出后替换。
