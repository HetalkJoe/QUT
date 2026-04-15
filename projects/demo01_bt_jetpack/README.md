# 车载蓝牙电话通话状态机 Demo

> 基于 Jetpack Lifecycle + ViewModel + LiveData 的学习用 Demo，模拟车机环境下蓝牙电话的通话状态机，为后续 JUnit5 + Mockito 单元测试练习（冲击 80% 覆盖率）提供可测试的业务代码。

---

## 目录

- [项目背景](#项目背景)
- [功能概览](#功能概览)
- [架构设计](#架构设计)
- [项目结构](#项目结构)
- [各文件核心内容](#各文件核心内容)
- [状态机设计](#状态机设计)
- [异常防护机制](#异常防护机制)
- [构建与运行](#构建与运行)
- [后续：编写单元测试](#后续编写单元测试)

---

## 项目背景

|   | 说明 |
|---|------|
| **最终目标** | 在车机环境下，对蓝牙电话模块做覆盖率达到 80% 的单元测试 |
| **本 Demo 定位** | 学习用 Demo，不对接真实蓝牙硬件，用 Fake/模拟实现替代底层系统调用 |
| **聚焦范围** | 仅实现 **通话状态机**（五状态），联系人匹配、通话记录、音频焦点等暂不实现 |

## 功能概览

| 编号 | 功能 | 说明 | 对应状态转移 |
|:----:|------|------|-------------|
| F1 | 蓝牙连接/断开 | 模拟连接/断开，显示连接状态和设备名 | — |
| F2 | 来电 → 接听/拒接 | 模拟来电，接听进入通话或拒接回到空闲 | IDLE→INCOMING→ACTIVE / IDLE→INCOMING→IDLE |
| F3 | 拨号 | 输入号码拨出，含空号码/null 校验 | IDLE→OUTGOING→ACTIVE / IDLE→OUTGOING→IDLE |
| F4 | 挂断 | 通话中挂断，回到空闲 | ACTIVE→IDLE / HELD→IDLE |
| F5 | 保持/恢复 | 通话中保持、保持中恢复 | ACTIVE↔HELD |
| F6 | 断连强制清理 | 任何状态下蓝牙断连 → 强制回到 IDLE + 资源释放 | *→IDLE |
| F7 | 资源管理 | start 注册回调、stop 解绑回调 + 状态重置，幂等 | — |

## 架构设计

采用 **三层分离架构**，业务逻辑集中在 ViewModel 层，单测覆盖率 80% 的目标主要靠测试这一层来达成：

```
┌─────────────────────────────────────────────────────────┐
│  UI 层（MainActivity）                                    │  ← 观察 LiveData、展示状态、转发用户操作
├─────────────────────────────────────────────────────────┤
│  业务决策层（BluetoothPhoneViewModel + 通话状态机）         │  ← 单元测试主战场（80%覆盖率来自这里）
├─────────────────────────────────────────────────────────┤
│  适配层（IHfpClient 接口 + FakeHfpClient 实现）            │  ← 封装蓝牙外部依赖（Mock 边界）
└─────────────────────────────────────────────────────────┘
```

### 可测试性设计要点

| 设计 | 做法 | 目的 |
|------|------|------|
| **接口隔离** | 业务层只依赖 `IHfpClient` 接口 | 测试时可用 Mockito Mock 替换 |
| **构造函数注入** | ViewModel 通过构造函数接收 `IHfpClient` + `Executor` | 不在内部 new，方便测试替换 |
| **Executor 注入** | 生产用线程池，测试用 `Runnable::run` | 测试中同步执行，断言确定性 |
| **LiveData 暴露** | 所有状态通过 LiveData 对外暴露 | 配合 `InstantTaskExecutorRule` 可同步断言 |
| **无 Context 依赖** | ViewModel 不持有 Activity/Context 引用 | 可在纯 JVM 环境运行测试 |

## 项目结构

```
demo01_bt_jetpack/
├── .gitignore
├── README.md                              ← 本文件
├── build.gradle                           ← 根构建文件 (AGP 9.1.0)
├── settings.gradle                        ← 项目设置
├── gradle.properties                      ← Gradle 属性配置
├── local.properties                       ← SDK 路径
├── gradlew                                ← Gradle Wrapper 脚本
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties          ← Gradle 9.3.1
├── prompt.md                              ← 需求描述
├── specs/002-bt-call-statemachine/        ← 规格文档（speckit 生成）
│   ├── spec.md                            ← 功能规格
│   ├── plan.md                            ← 技术方案
│   ├── tasks.md                           ← 任务清单（35/35 ✅）
│   ├── research.md                        ← 技术决策记录
│   ├── data-model.md                      ← 实体与状态转移定义
│   ├── quickstart.md                      ← 构建运行指南
│   ├── contracts/
│   │   ├── ihfp-client.md                 ← IHfpClient 接口契约
│   │   ├── hfp-callback.md                ← HfpCallback 接口契约
│   │   └── viewmodel-api.md               ← ViewModel 公开 API 契约
│   └── checklists/
│       └── requirements.md                ← 规格质量检查清单（12/12 ✅）
└── app/
    ├── build.gradle                       ← 构建配置 + 测试依赖预留
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/example/btphone/
        │   ├── model/                     ← 模型层
        │   │   ├── CallState.java         ← 5 种状态枚举 + 中文显示文本
        │   │   └── RawState.java          ← 原始 int 常量 + toCallState 映射
        │   ├── callback/                  ← 回调接口
        │   │   └── HfpCallback.java       ← 蓝牙事件回调（2 个方法）
        │   ├── client/                    ← 适配层
        │   │   ├── IHfpClient.java        ← 蓝牙能力接口（7 个方法，Mock 边界）
        │   │   └── FakeHfpClient.java     ← 模拟实现（Demo 运行用）
        │   ├── viewmodel/                 ← 业务决策层
        │   │   └── BluetoothPhoneViewModel.java  ← 状态机核心（单测主战场）
        │   └── ui/                        ← UI 层
        │       └── MainActivity.java      ← 观察 LiveData + 转发操作
        └── res/
            ├── layout/
            │   └── activity_main.xml      ← 两区布局（状态展示 + 模拟控制）
            └── values/
                ├── strings.xml            ← 中文字符串资源
                └── colors.xml             ← 各状态对应颜色资源
```

## 各文件核心内容

### 模型层 — `model/`

#### `CallState.java` — 通话状态枚举

5 种状态，每种附带中文显示文本，供 UI 层直接使用：

| 枚举值 | 显示文本 | 说明 |
|--------|---------|------|
| `IDLE` | 空闲 | 无通话 |
| `INCOMING` | 来电中 | 有来电，振铃中 |
| `OUTGOING` | 拨号中 | 正在拨出，等待对方接听 |
| `ACTIVE` | 通话中 | 通话进行中 |
| `HELD` | 保持中 | 通话保持 |

#### `RawState.java` — 原始状态常量

模拟蓝牙 HFP 协议栈回传的 `int` 值（0~4），提供 `toCallState(int)` 映射方法。未知状态防御性映射到 `IDLE`。

### 接口层 — `callback/` + `client/`

#### `HfpCallback.java` — 蓝牙事件回调接口

| 方法 | 说明 |
|------|------|
| `onCallStateChanged(int rawState, String number)` | 通话状态变化时回调 |
| `onConnectionStateChanged(boolean connected, String deviceName)` | 连接状态变化时回调 |

#### `IHfpClient.java` — 蓝牙 HFP 能力接口（**Mock 边界**）

| 方法 | 返回值 | 说明 |
|------|--------|------|
| `isConnected()` | `boolean` | 查询连接状态 |
| `registerCallback(HfpCallback)` | `void` | 注册回调（幂等） |
| `unregisterCallback(HfpCallback)` | `void` | 解绑回调（幂等） |
| `dial(String number)` | `boolean` | 发起拨号 |
| `acceptCall()` | `boolean` | 接听来电 |
| `rejectCall()` | `boolean` | 拒接来电 |
| `hangupCall()` | `boolean` | 挂断通话 |

### 适配层 — `client/`

#### `FakeHfpClient.java` — IHfpClient 的模拟实现

> **Fake vs Mock 的区别**：Fake 拥有简化但完整的内部逻辑，可独立运行，适合做 Demo 演示；Mock 由 Mockito 动态生成，只关心"方法是否被调用、参数是否正确"，适合单元测试。

实现了 IHfpClient 的 7 个方法，额外提供以下 **模拟控制方法**（供 Demo UI 调用）：

| 方法 | 说明 |
|------|------|
| `simulateConnect(String deviceName)` | 模拟蓝牙连接 |
| `simulateDisconnect()` | 模拟蓝牙断开（清理所有通话状态） |
| `simulateIncomingCall(String number)` | 模拟来电事件 |
| `simulateRemoteAnswer()` | 模拟对方接听（拨出后） |
| `simulateHold()` | 模拟通话保持 |
| `simulateResume()` | 模拟通话恢复 |

### 业务决策层 — `viewmodel/`（**单测主战场**）

#### `BluetoothPhoneViewModel.java`

**构造注入**：`IHfpClient` + `Executor`

**LiveData 字段**（对外只读）：

| 字段 | 类型 | 初始值 | 说明 |
|------|------|--------|------|
| `callState` | `LiveData<CallState>` | `IDLE` | 当前通话状态 |
| `connected` | `LiveData<Boolean>` | `false` | 蓝牙连接状态 |
| `deviceName` | `LiveData<String>` | `""` | 已连接设备名 |
| `phoneNumber` | `LiveData<String>` | `""` | 当前通话号码 |
| `errorMessage` | `LiveData<String>` | `null` | 错误提示信息 |

**生命周期方法**：

| 方法 | 说明 |
|------|------|
| `start()` | 注册蓝牙回调（幂等，已启动时忽略） |
| `stop()` | 解绑回调 + 状态重置为 IDLE（幂等，已停止时忽略） |

**用户操作方法**（每个都含前置校验）：

| 方法 | 前置条件 | 成功行为 |
|------|---------|---------|
| `dial(String number)` | 已连接 + 号码非空 + 状态为 IDLE | IDLE → OUTGOING |
| `acceptCall()` | 已连接 + 状态为 INCOMING | INCOMING → ACTIVE |
| `rejectCall()` | 已连接 + 状态为 INCOMING | INCOMING → IDLE |
| `hangupCall()` | 已连接 + 状态为 ACTIVE/HELD | → IDLE |
| `holdCall()` | 已连接 + 状态为 ACTIVE | ACTIVE → HELD |
| `resumeCall()` | 已连接 + 状态为 HELD | HELD → ACTIVE |

**核心内部方法**：

| 方法 | 职责 |
|------|------|
| `handleCallStateChanged()` | 状态机转移逻辑：started 检查 → 去重 → 合法性校验 → 状态更新 |
| `handleConnectionStateChanged()` | 连接状态处理：断连时强制 IDLE + 清理所有通话信息 |
| `isValidTransition()` | 合法状态转移白名单校验 |

### UI 层 — `ui/`

#### `MainActivity.java`

职责清晰，**不包含任何业务逻辑**：

| 职责 | 实现方式 |
|------|---------|
| 观察 LiveData → 更新 UI | `observe()` 各 LiveData 字段 |
| 根据状态切换按钮可见性 | `updateCallStateUI(CallState)` |
| 转发用户操作 | 按钮点击 → `viewModel.xxx()` 或 `fakeHfpClient.simulateXxx()` |
| 生命周期绑定 | `LifecycleEventObserver` → ON_START/ON_STOP → start/stop |
| 错误提示 | 观察 `errorMessage` LiveData → Toast |

### 布局 — `res/layout/activity_main.xml`

两区设计，按钮大小适合车机触摸操作：

| 区域 | 内容 |
|------|------|
| **状态展示区**（上半部分） | 连接状态、设备名、通话状态（32sp 大字 + 彩色）、号码、操作按钮（接听/拒接/挂断/保持/恢复） |
| **模拟控制区**（下半部分） | 连接/断开、来电模拟（输入框+按钮）、拨号（输入框+按钮）、对方接听 |

## 状态机设计

### 状态转移图

```
                    收到来电事件
            ┌──────────────────────┐
            │                      ▼
          IDLE ──── 用户拨号 ──→ OUTGOING
            ▲                      │
            │                      │ 对方接听
     用户拒接│                      ▼
     蓝牙断连│    INCOMING ──→  ACTIVE ←──→ HELD
            │     用户接听        │           │
            │                     │ 挂断      │ 蓝牙断连
            └─────────────────────┘           │
            ▲                                 │
            └─────────────────────────────────┘

  ★ 任何状态 → IDLE：蓝牙断连时强制回到 IDLE 并释放所有资源
```

### 合法状态转移表

| 当前状态 | 事件/动作 | 目标状态 | 前置条件 |
|---------|----------|---------|---------|
| IDLE | 收到来电事件 | INCOMING | 蓝牙已连接 |
| IDLE | 用户拨号 | OUTGOING | 蓝牙已连接 + 号码非空非 null |
| INCOMING | 用户接听 | ACTIVE | — |
| INCOMING | 用户拒接 | IDLE | — |
| INCOMING | 蓝牙断连 | IDLE | — |
| OUTGOING | 对方接听 | ACTIVE | — |
| OUTGOING | 用户取消 | IDLE | — |
| OUTGOING | 蓝牙断连 | IDLE | — |
| ACTIVE | 用户挂断 | IDLE | — |
| ACTIVE | 用户保持 | HELD | — |
| ACTIVE | 蓝牙断连 | IDLE | — |
| HELD | 用户恢复 | ACTIVE | — |
| HELD | 蓝牙断连 | IDLE | — |

## 异常防护机制

这些防护分支是 **单测覆盖率的关键来源**：

| 防护项 | 实现位置 | 处理方式 |
|--------|---------|---------|
| 重复事件去重 | `handleCallStateChanged()` | 新旧状态相同则忽略，不触发 LiveData 更新 |
| 非法状态转移 | `isValidTransition()` | 不在白名单中的转移保持当前状态，设置错误提示 |
| stop 后回调忽略 | `handleCallStateChanged()` / `handleConnectionStateChanged()` | 检查 `started` 标志位，false 时直接返回 |
| start/stop 幂等 | `start()` / `stop()` | 检查 `started` 标志位，避免重复注册/解绑 |
| 蓝牙未连接操作拒绝 | 所有用户操作方法 | 前置 `isConnected()` 检查，未连接时设置错误提示 |
| 断连强制清理 | `handleConnectionStateChanged()` | 断连时强制 IDLE + 清空号码，避免"幽灵通话" |

## 构建与运行

### 环境要求

| 项目 | 要求 |
|------|------|
| JDK | 17+ |
| Android SDK | API 29+ 平台 |
| Gradle | 9.3.1（Wrapper 已包含） |
| AGP | 9.1.0 |

### 构建命令

```bash
cd UT/projects/demo01_bt_jetpack

# 构建 debug APK
./gradlew assembleDebug

# 安装到连接的设备/模拟器
./gradlew installDebug
```

或直接在 Android Studio 中打开 `demo01_bt_jetpack` 目录，点击 Run。

### Demo 使用流程

1. **启动应用** → 界面分为上下两个区域
2. **模拟蓝牙连接** → 点击"模拟连接"，上方显示"蓝牙已连接 + CarBT-Device"
3. **模拟来电** → 输入来电号码，点击"模拟来电"，上方显示"来电中"
4. **接听/拒接** → 点击"接听"进入通话中，或"拒接"回到空闲
5. **拨号** → 输入号码，点击"拨号"，进入拨号中状态
6. **模拟对方接听** → 点击"对方接听"，进入通话中
7. **保持/恢复** → 通话中点"保持"，保持中点"恢复"
8. **挂断** → 点击"挂断"回到空闲
9. **模拟断连** → 在任意状态下点"模拟断开"，系统强制回到空闲

## 后续：编写单元测试

测试依赖已在 `app/build.gradle` 中预留：

```groovy
// JUnit5
testImplementation 'org.junit.jupiter:junit-jupiter-api:5.10.2'
testImplementation 'org.junit.jupiter:junit-jupiter-params:5.10.2'
testRuntimeOnly 'org.junit.jupiter:junit-jupiter-engine:5.10.2'

// Mockito
testImplementation 'org.mockito:mockito-core:5.11.0'
testImplementation 'org.mockito:mockito-junit-jupiter:5.11.0'

// arch-core-testing（LiveData 同步测试支持）
testImplementation 'androidx.arch.core:core-testing:2.2.0'
```

### 测试要点

| 项目 | 说明 |
|------|------|
| **测试目标** | `BluetoothPhoneViewModel`（业务决策层） |
| **Mock 对象** | `IHfpClient`（通过 Mockito Mock） |
| **Executor** | 测试中使用 `Runnable::run` 同步执行器 |
| **LiveData 断言** | 配合 `InstantTaskExecutorRule` 使 LiveData 同步更新 |
| **覆盖率目标** | 80%，主要来自状态转移路径 + 异常防护分支 |

### 技术栈约束

| 项目 | 选择 |
|------|------|
| 语言 | Java（不用 Kotlin） |
| 最低兼容 | Android 10（API 29） |
| Jetpack | Lifecycle + ViewModel + LiveData |
| UI | 原生 Android View（XML 布局，不用 Compose） |
| 构建 | Gradle + Android Gradle Plugin |

---

> 代码注释使用中文，关键业务逻辑处说明"为什么这么做"，方便后续写单测时理解意图。
