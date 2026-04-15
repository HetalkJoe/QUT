# Tasks: 车载蓝牙电话通话状态机 Demo

**Input**: Design documents from `/specs/002-bt-call-statemachine/`
**Prerequisites**: plan.md (required), spec.md (required), research.md, data-model.md, contracts/

**Tests**: 不生成测试代码（spec 明确要求用户后续自行练习编写单元测试）。仅在 build.gradle 中预留测试依赖。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Android app**: `app/src/main/java/com/example/btphone/` for Java sources
- **Resources**: `app/src/main/res/` for layouts, strings, colors
- **Build config**: `app/build.gradle` and root `build.gradle`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Android 项目初始化、Gradle 构建配置、基础目录结构

- [X] T001 创建 Android 项目根目录结构，包含 settings.gradle、根 build.gradle、gradle.properties 和 local.properties
- [X] T002 创建 app/build.gradle，配置 compileSdk=34、minSdk=29、targetSdk=34，添加 Jetpack Lifecycle/ViewModel/LiveData 依赖，预留 JUnit5 + Mockito + arch-core-testing 测试依赖
- [X] T003 [P] 创建 app/src/main/AndroidManifest.xml，声明 MainActivity 和应用基本配置
- [X] T004 [P] 创建 app/src/main/res/values/strings.xml，定义所有 UI 文本字符串资源（状态文本、按钮文本、提示信息）
- [X] T005 [P] 创建 app/src/main/res/values/colors.xml，定义各通话状态对应的颜色资源

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 所有 User Story 共享的模型层和接口层，必须在实现任何 Story 之前完成

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [x] T006 [P] 创建 CallState 枚举类，定义 IDLE/INCOMING/OUTGOING/ACTIVE/HELD 五种状态及对应中文显示文本，在 app/src/main/java/com/example/btphone/model/CallState.java
- [x] T007 [P] 创建 RawState 常量类，定义蓝牙 HFP 原始状态 int 常量（0~4）及 toCallState 映射方法，在 app/src/main/java/com/example/btphone/model/RawState.java
- [x] T008 [P] 创建 HfpCallback 回调接口，声明 onCallStateChanged(int rawState, String number) 和 onConnectionStateChanged(boolean connected, String deviceName)，在 app/src/main/java/com/example/btphone/callback/HfpCallback.java
- [x] T009 [P] 创建 IHfpClient 接口，声明 isConnected/registerCallback/unregisterCallback/dial/acceptCall/rejectCall/hangupCall 共 7 个方法，在 app/src/main/java/com/example/btphone/client/IHfpClient.java

**Checkpoint**: 模型层和接口层完成，所有 User Story 的实现基础已就绪

---

## Phase 3: User Story 1 - 蓝牙设备连接管理 (Priority: P1) 🎯 MVP

**Goal**: 实现蓝牙连接/断开的模拟功能，ViewModel 能响应连接状态变化并通过 LiveData 通知 UI

**Independent Test**: 模拟连接/断开操作，验证界面显示正确的连接状态和设备名称

### Implementation for User Story 1

- [x] T010 [US1] 创建 FakeHfpClient 实现 IHfpClient 接口，内部维护连接状态和已注册回调列表，提供 simulateConnect(String deviceName) 和 simulateDisconnect() 公开方法触发 onConnectionStateChanged 回调，在 app/src/main/java/com/example/btphone/client/FakeHfpClient.java
- [x] T011 [US1] 创建 BluetoothPhoneViewModel 骨架，通过构造函数注入 IHfpClient 和 Executor，声明 callState/connected/deviceName/phoneNumber 四个 MutableLiveData 字段，实现 start()/stop() 生命周期方法（注册/解绑 HfpCallback），实现 onConnectionStateChanged 回调处理（连接时更新状态，断连时强制 IDLE），在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T012 [US1] 创建 activity_main.xml 布局文件，分为上下两个区域：上方状态展示区（连接状态 TextView + 设备名 TextView + 通话状态 TextView + 号码 TextView + 操作按钮区域）和下方模拟控制区（连接/断开按钮），在 app/src/main/res/layout/activity_main.xml
- [x] T013 [US1] 创建 MainActivity，实例化 FakeHfpClient 和 BluetoothPhoneViewModel，观察 connected/deviceName LiveData 更新 UI，绑定 Lifecycle 调用 start/stop，连接模拟控制区的连接/断开按钮到 FakeHfpClient，在 app/src/main/java/com/example/btphone/ui/MainActivity.java

**Checkpoint**: 应用可运行，能模拟蓝牙连接/断开并在 UI 上显示状态变化

---

## Phase 4: User Story 2 - 来电接听与拒接 (Priority: P1)

**Goal**: 实现来电模拟、接听和拒接功能，ViewModel 处理 IDLE→INCOMING→ACTIVE 或 IDLE→INCOMING→IDLE 的状态转移

**Independent Test**: 模拟来电、点击接听/拒接，验证状态转移和 UI 更新

### Implementation for User Story 2

- [x] T014 [US2] 在 FakeHfpClient 中添加 simulateIncomingCall(String number) 方法，触发 onCallStateChanged(INCOMING, number) 回调，在 app/src/main/java/com/example/btphone/client/FakeHfpClient.java
- [x] T015 [US2] 在 BluetoothPhoneViewModel 中实现 onCallStateChanged 回调处理（INCOMING 状态转移），实现 acceptCall() 和 rejectCall() 方法，包含状态校验和 LiveData 更新，在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T016 [US2] 在 activity_main.xml 中添加来电模拟控制区域（来电号码输入框 + 模拟来电按钮），添加接听和拒接操作按钮，在 app/src/main/res/layout/activity_main.xml
- [x] T017 [US2] 在 MainActivity 中观察 callState/phoneNumber LiveData，根据状态动态显示/隐藏接听和拒接按钮，绑定来电模拟控制和接听/拒接按钮事件，在 app/src/main/java/com/example/btphone/ui/MainActivity.java

**Checkpoint**: 能模拟来电并进行接听/拒接操作，状态转移正确

---

## Phase 5: User Story 3 - 主动拨号 (Priority: P1)

**Goal**: 实现主动拨号功能，包含号码校验和 IDLE→OUTGOING 的状态转移，以及模拟对方接听（OUTGOING→ACTIVE）

**Independent Test**: 输入号码拨号、模拟对方接听/不接听，验证完整拨号流程

### Implementation for User Story 3

- [x] T018 [US3] 在 FakeHfpClient 中实现 dial() 方法逻辑（校验连接状态和号码有效性，成功时触发 OUTGOING 回调），添加 simulateRemoteAnswer() 方法触发 onCallStateChanged(ACTIVE, number)，在 app/src/main/java/com/example/btphone/client/FakeHfpClient.java
- [x] T019 [US3] 在 BluetoothPhoneViewModel 中实现 dial(String number) 方法，包含蓝牙连接校验、号码非空非null校验、失败时设置错误提示 LiveData，在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T020 [US3] 在 activity_main.xml 中添加拨号控制区域（拨号号码输入框 + 拨号按钮 + 模拟对方接听按钮），在 app/src/main/res/layout/activity_main.xml
- [x] T021 [US3] 在 MainActivity 中绑定拨号控制区和模拟对方接听按钮事件，观察错误提示 LiveData 并用 Toast 显示，在 app/src/main/java/com/example/btphone/ui/MainActivity.java

**Checkpoint**: 能拨号、校验号码、模拟对方接听，完整拨号流程可用

---

## Phase 6: User Story 4 - 通话挂断 (Priority: P2)

**Goal**: 实现通话挂断功能，从 ACTIVE 状态回到 IDLE 并清除通话信息

**Independent Test**: 在通话中点击挂断，验证状态回到空闲且号码清除

### Implementation for User Story 4

- [x] T022 [US4] 在 FakeHfpClient 中实现 hangupCall() 方法逻辑（触发 IDLE 回调并清除内部通话状态），在 app/src/main/java/com/example/btphone/client/FakeHfpClient.java
- [x] T023 [US4] 在 BluetoothPhoneViewModel 中实现 hangupCall() 方法，校验当前状态为 ACTIVE 或 HELD，成功时委托 IHfpClient.hangupCall()，在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T024 [US4] 在 activity_main.xml 中添加挂断按钮，在 MainActivity 中根据 callState 动态显示挂断按钮（仅 ACTIVE/HELD 状态可见），绑定点击事件，在 app/src/main/java/com/example/btphone/ui/MainActivity.java

**Checkpoint**: 挂断功能完整可用

---

## Phase 7: User Story 5 - 通话保持与恢复 (Priority: P2)

**Goal**: 实现 ACTIVE↔HELD 的双向状态转移

**Independent Test**: 在通话中保持、再恢复，验证状态双向转移正确

### Implementation for User Story 5

- [x] T025 [US5] 在 FakeHfpClient 中添加内部保持状态追踪，支持 holdCall()/resumeCall() 的模拟回调触发（HELD/ACTIVE 状态切换），在 app/src/main/java/com/example/btphone/client/FakeHfpClient.java
- [x] T026 [US5] 在 BluetoothPhoneViewModel 中实现 holdCall() 和 resumeCall() 方法，校验当前状态合法性，处理 onCallStateChanged 中的 HELD 状态转移，在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T027 [US5] 在 activity_main.xml 中添加保持和恢复按钮，在 MainActivity 中根据 callState 动态显示（ACTIVE 时显示保持按钮，HELD 时显示恢复按钮），绑定点击事件，在 app/src/main/java/com/example/btphone/ui/MainActivity.java

**Checkpoint**: 保持/恢复功能完整可用

---

## Phase 8: User Story 6 - 资源生命周期管理 (Priority: P2)

**Goal**: 确保 start/stop 幂等性，stop 后回调被忽略

**Independent Test**: 重复调用 start/stop 验证不崩溃，stop 后触发回调验证状态不变

### Implementation for User Story 6

- [x] T028 [US6] 在 BluetoothPhoneViewModel 中添加 started 标志位，在 start() 中检查避免重复注册（幂等），在 stop() 中检查避免重复解绑（幂等），在 onCallStateChanged/onConnectionStateChanged 回调入口处检查 started 标志位（stop 后忽略回调），在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java

**Checkpoint**: 生命周期管理健壮，重复调用和 stop 后回调均安全处理

---

## Phase 9: User Story 7 - 异常防护与容错 (Priority: P3)

**Goal**: 实现重复事件去重、非法状态转移防护、蓝牙未连接操作拒绝

**Independent Test**: 注入各种异常事件（重复状态、非法转移、未连接操作），验证系统不崩溃且状态一致

### Implementation for User Story 7

- [x] T029 [US7] 在 BluetoothPhoneViewModel 的 onCallStateChanged 中添加重复事件去重逻辑（比较新旧状态，相同则忽略），添加非法状态转移防护（不在合法转移表中的转移保持当前状态并设置错误提示），在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T030 [US7] 在 BluetoothPhoneViewModel 的所有用户操作方法（dial/acceptCall/rejectCall/hangupCall/holdCall/resumeCall）中统一添加蓝牙连接状态校验前置检查，未连接时设置错误提示并返回，在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T031 [US7] 在 MainActivity 中观察错误提示 LiveData，使用 Toast 统一展示所有异常操作的提示信息，在 app/src/main/java/com/example/btphone/ui/MainActivity.java

**Checkpoint**: 所有异常场景均被防护，系统不崩溃且反馈清晰

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: 全局优化、代码注释完善、最终验证

- [x] T032 [P] 在 BluetoothPhoneViewModel 的关键业务逻辑处添加中文注释，说明"为什么这么做"（为后续单测理解意图），在 app/src/main/java/com/example/btphone/viewmodel/BluetoothPhoneViewModel.java
- [x] T033 [P] 在 FakeHfpClient 中添加中文注释，说明 Fake 与 Mock 的区别和各模拟方法的设计意图，在 app/src/main/java/com/example/btphone/client/FakeHfpClient.java
- [x] T034 [P] 优化 activity_main.xml 布局样式，确保状态展示区和模拟控制区视觉分隔清晰，按钮大小适合车机触摸操作
- [x] T035 按照 quickstart.md 流程完整走一遍 Demo 使用流程（连接→来电→接听→挂断→拨号→对方接听→保持→恢复→断连），验证 FR-002（完整五状态状态机）的所有状态转移正确

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies - can start immediately
- **Foundational (Phase 2)**: Depends on T001, T002 completion - BLOCKS all user stories
- **US1 (Phase 3)**: Depends on Phase 2 (T006-T009) completion
- **US2 (Phase 4)**: Depends on US1 (Phase 3) completion（需要 FakeHfpClient 和 ViewModel 骨架）
- **US3 (Phase 5)**: Depends on US1 (Phase 3) completion（需要 FakeHfpClient 和 ViewModel 骨架）
- **US4 (Phase 6)**: Depends on US2 or US3 completion（需要 ACTIVE 状态可达）
- **US5 (Phase 7)**: Depends on US4 completion（需要 ACTIVE 状态和 hangup 已实现）
- **US6 (Phase 8)**: Depends on US1 completion（需要 ViewModel 骨架，可与 US4/US5 并行）
- **US7 (Phase 9)**: Depends on US1-US5 completion（需要所有状态转移已实现才能添加防护）
- **Polish (Phase 10)**: Depends on all user stories completion

### User Story Dependencies

- **US1 (P1)**: Foundation → 独立实现
- **US2 (P1)**: US1 → 在 US1 的 ViewModel 骨架上增量添加来电逻辑
- **US3 (P1)**: US1 → 在 US1 的 ViewModel 骨架上增量添加拨号逻辑（可与 US2 并行）
- **US4 (P2)**: US2 或 US3 → 需要 ACTIVE 状态可达
- **US5 (P2)**: US4 → 需要 ACTIVE 状态和挂断基础
- **US6 (P2)**: US1 → 仅需 ViewModel 骨架（可与 US2-US5 并行）
- **US7 (P3)**: US1-US5 → 需要所有正常路径已实现

### Within Each User Story

- Models before services (already in Foundation)
- ViewModel logic before UI
- FakeHfpClient changes before ViewModel changes
- ViewModel changes before MainActivity changes

### Parallel Opportunities

- Phase 1: T003, T004, T005 can run in parallel
- Phase 2: T006, T007, T008, T009 can all run in parallel
- Phase 4 (US2) and Phase 5 (US3) can run in parallel after US1 completion
- Phase 8 (US6) can run in parallel with US4/US5
- Phase 10: T032, T033, T034 can run in parallel

---

## Parallel Example: Foundational Phase

```text
# Launch all foundational tasks together (different files):
Task T006: "Create CallState.java"
Task T007: "Create RawState.java"
Task T008: "Create HfpCallback.java"
Task T009: "Create IHfpClient.java"
```

## Parallel Example: After US1 Completion

```text
# These can proceed in parallel after US1:
Phase 4 (US2): "来电接听与拒接"
Phase 5 (US3): "主动拨号"
Phase 8 (US6): "资源生命周期管理"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup (T001-T005)
2. Complete Phase 2: Foundational (T006-T009)
3. Complete Phase 3: User Story 1 (T010-T013)
4. **STOP and VALIDATE**: 运行应用，验证蓝牙连接/断开模拟功能
5. 应用可运行，基础架构验证通过

### Incremental Delivery

1. Setup + Foundational → 项目骨架就绪
2. Add US1 → 连接管理可用 → **MVP!**
3. Add US2 + US3 (parallel) → 来电和拨号核心流程可用
4. Add US4 → 挂断可用 → 完整通话流程闭环
5. Add US5 → 保持/恢复可用 → 完整状态机
6. Add US6 → 生命周期健壮性
7. Add US7 → 异常防护完善 → 80% 覆盖率就绪
8. Polish → 注释完善、UI 优化

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- 不生成测试代码，用户后续自行编写 JUnit5 + Mockito 单元测试
- 代码注释使用中文，关键业务逻辑注释说明"为什么这么做"
- 所有操作在 `UT/projects/demo01_bt_jetpack` 目录下进行，不污染其他目录
- Commit after each phase or logical group
- Stop at any checkpoint to validate story independently
