# Implementation Plan: 车载蓝牙电话通话状态机 Demo

**Branch**: `002-bt-call-statemachine` | **Date**: 2026-04-03 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/002-bt-call-statemachine/spec.md`

**Note**: This template is filled in by the `/speckit.plan` command. See `.specify/templates/plan-template.md` for the execution workflow.

## Summary

构建一个车载蓝牙电话通话状态机学习 Demo，采用三层分离架构（UI → ViewModel → 适配层），实现包含五种状态（IDLE/INCOMING/OUTGOING/ACTIVE/HELD）的完整通话状态机。业务逻辑集中在 ViewModel 层，通过接口隔离和构造函数注入实现高可测试性，目标是为后续 JUnit5 + Mockito 单元测试练习提供 80% 覆盖率的可测试业务代码。

## Technical Context

**Language/Version**: Java (JDK 17+), 不使用 Kotlin  
**Primary Dependencies**: AndroidX Lifecycle + ViewModel + LiveData (Jetpack 三件套)  
**Storage**: N/A（无持久化需求）  
**Testing**: JUnit5 + Mockito + arch-core-testing（预留依赖，不生成测试代码）  
**Target Platform**: Android 10+ (API 29), 车机环境  
**Project Type**: mobile-app (Android 学习 Demo)  
**Performance Goals**: N/A（学习 demo，无性能要求）  
**Constraints**: 纯 Java、不对接真实蓝牙硬件、XML 布局（不用 Compose）、单页面设计  
**Scale/Scope**: 单个 Activity、1 个 ViewModel、2 个接口、1 个 Fake 实现、5 个包

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution 文件为未填写的模板（全是占位符），无实质性门控规则。

- **Pre-Phase 0**: PASS（无约束需检查）
- **Post-Phase 1**: PASS（无约束需检查）

## Project Structure

### Documentation (this feature)

```text
specs/002-bt-call-statemachine/
├── plan.md              # This file (/speckit.plan command output)
├── research.md          # Phase 0 output — 技术决策记录
├── data-model.md        # Phase 1 output — 实体、状态转移、验证规则
├── quickstart.md        # Phase 1 output — 构建运行与使用指南
├── contracts/           # Phase 1 output — 接口契约
│   ├── ihfp-client.md   #   IHfpClient 接口契约
│   ├── hfp-callback.md  #   HfpCallback 接口契约
│   └── viewmodel-api.md #   BluetoothPhoneViewModel 公开 API 契约
├── checklists/
│   └── requirements.md  # 规格质量检查清单
└── tasks.md             # Phase 2 output (/speckit.tasks command - NOT created by /speckit.plan)
```

### Source Code (repository root)

```text
app/
└── src/
    └── main/
        ├── java/com/example/btphone/
        │   ├── model/                 ← CallState 枚举、RawState 常量
        │   │   ├── CallState.java
        │   │   └── RawState.java
        │   ├── callback/              ← HfpCallback 回调接口
        │   │   └── HfpCallback.java
        │   ├── client/                ← IHfpClient 接口 + FakeHfpClient 实现
        │   │   ├── IHfpClient.java
        │   │   └── FakeHfpClient.java
        │   ├── viewmodel/             ← 状态机核心（单测主战场）
        │   │   └── BluetoothPhoneViewModel.java
        │   └── ui/                    ← Activity + 布局
        │       └── MainActivity.java
        ├── res/
        │   ├── layout/
        │   │   └── activity_main.xml
        │   └── values/
        │       ├── strings.xml
        │       └── colors.xml
        └── AndroidManifest.xml
```

**Structure Decision**: 采用 Android 标准单模块结构（app module），按功能分包（model、callback、client、viewmodel、ui）。这是 prompt.md 中明确指定的结构，与车载 Android 项目的典型组织方式一致。接口和实现分包放置（IHfpClient 和 FakeHfpClient 在同一个 client 包中，但通过接口隔离确保业务层不依赖具体实现）。

## Complexity Tracking

无 Constitution 违规项，无需记录复杂度论证。
