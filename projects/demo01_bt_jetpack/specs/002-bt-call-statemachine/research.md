# Research: 车载蓝牙电话通话状态机 Demo

**Branch**: `002-bt-call-statemachine` | **Date**: 2026-04-03

## 概述

本 feature 的技术栈和架构设计在 prompt.md 中已全部明确指定，无需额外研究。以下记录各项关键技术决策及其依据。

## 决策记录

### D1: 语言选择 — Java

- **Decision**: Java（不使用 Kotlin）
- **Rationale**: 与车载蓝牙电话实际开发环境一致，许多车机项目仍以 Java 为主语言。学习 demo 保持一致有助于后续迁移到实际项目。
- **Alternatives considered**: Kotlin — 更现代但与用户学习目标不匹配

### D2: 最低 API 级别 — Android 10 (API 29)

- **Decision**: minSdkVersion = 29
- **Rationale**: 车机普遍搭载 Android 10+，该版本对蓝牙 HFP 支持完善。
- **Alternatives considered**: API 26 (Android 8) — 覆盖更广但与车机目标不匹配

### D3: 架构模式 — 三层分离 + 构造函数注入

- **Decision**: UI 层（Activity）→ 业务决策层（ViewModel + 状态机）→ 适配层（IHfpClient 接口 + Fake 实现）
- **Rationale**: 
  - ViewModel 持有状态机逻辑，通过 LiveData 暴露状态，天然支持纯 JVM 单元测试
  - 构造函数注入 IHfpClient 和 Executor，测试时可替换为 Mock/Fake
  - 三层分离使得 80% 覆盖率目标集中在 ViewModel 这一层
- **Alternatives considered**: 
  - Repository pattern — 过度设计，demo 无持久化需求
  - Clean Architecture (UseCases) — 对学习 demo 增加不必要的复杂度

### D4: 状态机实现方式 — 枚举 + switch/if-else

- **Decision**: CallState 枚举定义五种状态，ViewModel 内通过条件分支处理状态转移
- **Rationale**: 
  - 对学习者直观易懂，状态转移逻辑一目了然
  - switch/if-else 产生的分支天然适合用 JUnit 参数化测试覆盖
  - 代码量适中，不过度抽象
- **Alternatives considered**: 
  - State pattern（状态模式/策略模式）— 更优雅但对初学者理解成本高
  - StateMachine 第三方库 — 增加额外依赖，与学习目标不符

### D5: 线程模型 — Executor 注入

- **Decision**: ViewModel 通过构造函数注入 Executor，回调处理通过 Executor 切换线程
- **Rationale**: 
  - 生产环境使用线程池 Executor
  - 测试环境使用 `Runnable::run`（同步 Executor），确保测试确定性
  - 这是车载系统中处理蓝牙回调的标准模式
- **Alternatives considered**: 
  - Handler/Looper — 需要 Android 环境，无法纯 JVM 测试
  - RxJava/Coroutines — 与 Java 语言约束和学习目标不匹配

### D6: Fake vs Mock 策略

- **Decision**: FakeHfpClient 作为 demo 运行时的模拟实现，单元测试时使用 Mockito Mock
- **Rationale**: 
  - Fake 提供完整模拟行为，支持 demo UI 交互演示
  - 单元测试时 Mock IHfpClient 接口，精确控制每个方法的返回值和回调时机
  - 两者分开放置，职责清晰
- **Alternatives considered**: 只用 Mock 不写 Fake — demo 运行时无法模拟交互

### D7: 测试框架 — JUnit5 + Mockito + arch-core-testing

- **Decision**: 预留测试依赖但不生成测试代码
- **Rationale**: 
  - JUnit5 提供参数化测试（@ParameterizedTest），适合覆盖状态机的多路径分支
  - Mockito 用于 Mock IHfpClient 接口
  - arch-core-testing 提供 InstantTaskExecutorRule，使 LiveData 在测试中同步更新
  - 用户需要自行练习编写测试以达到学习目的
- **Alternatives considered**: JUnit4 — 功能较弱，参数化测试不如 JUnit5 灵活

## 未解决项

无。所有技术决策均已明确。
