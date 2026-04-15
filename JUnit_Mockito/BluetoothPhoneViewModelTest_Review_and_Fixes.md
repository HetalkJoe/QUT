# BluetoothPhoneViewModelTest 代码审查与修复记录

> 本文档记录了 `BluetoothPhoneViewModelTest.java` 从编写到最终通过的完整问题排查、错误修复、优化改进过程，  
> 适合作为 JUnit5 + Mockito + LiveData 单元测试的实战经验参考。

---

## 目录

1. [环境配置问题](#1-环境配置问题)
2. [代码错误](#2-代码错误)
3. [优化改进](#3-优化改进)
4. [追问与深度分析](#4-追问与深度分析)
   - [4.1 为什么优化后覆盖率反而降低到 44%？](#41-为什么优化后覆盖率反而降低)
   - [4.2 为什么状态转移测试中不用 verify？](#42-为什么状态转移测试中不用-verify-hfpclient-的方法)
5. [最终结果](#5-最终结果)
6. [关键经验总结](#6-关键经验总结)

---

## 1. 环境配置问题

### 1.1 JUnit5 平台加载失败

**错误信息：**
```
Execution failed for task ':app:testDebugUnitTest'.
> Test process encountered an unexpected problem.
> Could not start Gradle Test Executor 1: Failed to load JUnit Platform.
```

**根因：**  
JUnit5 测试运行需要 `junit-platform-launcher` 作为 runtime 依赖，但 `build.gradle` 中只声明了 `junit-jupiter-api` 和 `junit-jupiter-engine`，缺少平台启动器。

**修复：**  
在 `app/build.gradle` 中添加：
```groovy
testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
```

**记忆点：**  
JUnit5 三件套缺一不可：

| 依赖 | 作用 | scope |
|------|------|-------|
| `junit-jupiter-api` | 编写测试用的注解和断言 | `testImplementation` |
| `junit-jupiter-engine` | JUnit5 测试执行引擎 | `testRuntimeOnly` |
| `junit-platform-launcher` | Gradle/IDE 启动测试的入口 | `testRuntimeOnly` |

---

### 1.2 LiveData 主线程断言失败

**错误信息：**
```
java.lang.RuntimeException: Method getMainLooper in android.os.Looper not mocked.
  at androidx.lifecycle.LiveData.assertMainThread(LiveData.java:501)
```

**根因：**  
`LiveData.setValue()` 内部调用 `assertMainThread()` 检查是否在 Android 主线程，纯 JVM 环境没有 `Looper`，直接抛异常。

**修复：**  
在 `@BeforeEach` 中用 `ArchTaskExecutor` 替换为同步执行器，`@AfterEach` 中还原：

```java
@BeforeEach
void setUp() {
    ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
        @Override
        public void executeOnDiskIO(Runnable runnable) { runnable.run(); }
        @Override
        public void postToMainThread(Runnable runnable) { runnable.run(); }
        @Override
        public boolean isMainThread() { return true; }
    });
    viewModel = new BluetoothPhoneViewModel(hfpClient, Runnable::run);
}

@AfterEach
void tearDown() {
    ArchTaskExecutor.getInstance().setDelegate(null);
}
```

**记忆点：**  
这是 JUnit5 下等价于 JUnit4 `InstantTaskExecutorRule` 的手动实现方式。`ArchTaskExecutor` 来自 `androidx.arch.core:core-testing` 库。

---

## 2. 代码错误

### 2.1 状态驱动路径不合法

**问题描述：**  
原始辅助方法 `simulateCallStateChanged` 直接把目标状态发给回调：
```java
// ❌ 原始写法
private void simulateCallStateChanged(int rawState, String number) {
    viewModel.start();
    Mockito.verify(hfpClient, Mockito.atLeastOnce()).registerCallback(callback.capture());
    callback.getValue().onCallStateChanged(rawState, number);
}
```

ViewModel 有严格的状态转移白名单（`isValidTransition`），例如：
- `IDLE → ACTIVE` 是 **非法** 的（必须经过 `INCOMING` 或 `OUTGOING`）
- `IDLE → HELD` 是 **非法** 的

直接跳到目标状态会被 ViewModel 拒绝，实际状态仍停留在 IDLE。

**受影响的测试：**

| 测试方法 | 期望状态 | 实际状态 | 结果 |
|----------|---------|---------|------|
| `acceptCallTest_notInComing` | OUTGOING | IDLE | 碰巧通过（IDLE 也不是 INCOMING） |
| `rejectCallTest_notInComing` | OUTGOING | IDLE | 碰巧通过 |
| `holdCallTest_notActive` | OUTGOING | IDLE | 碰巧通过 |
| `resumeCallTest_notHeld` | ACTIVE | IDLE | 碰巧通过 |
| `hangupCallTest_notActiveOrHeld` | OUTGOING | IDLE | 碰巧通过 |
| `dialTest_notIdle` | OUTGOING | IDLE | 碰巧通过 |

> **"碰巧通过"是比测试失败更危险的事**——它给你一种虚假的安全感，掩盖了测试根本没覆盖到预期场景。

**修复：**  
使用合法路径驱动的辅助方法，一步步走合法转移：
```java
// ✅ 修复后
private void driveToIncoming(String number) {
    cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, number);
}
private void driveToOutgoing(String number) {
    cb.onCallStateChanged(RawState.CALL_STATE_OUTGOING, number);
}
private void driveToActive(String number) {
    driveToIncoming(number);
    cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, number);
}
private void driveToHeld(String number) {
    driveToActive(number);
    cb.onCallStateChanged(RawState.CALL_STATE_HELD, number);
}
```

---

### 2.2 IDLE → IDLE 无效事件

**问题描述：**  
部分测试先发 `CallState.IDLE.ordinal()`（即 0），但 ViewModel 初始状态本来就是 IDLE，去重逻辑 `if (newState == currentState) return` 会直接忽略这个事件。

```java
// ❌ 这一行完全无效
simulateCallStateChanged(CallState.IDLE.ordinal(), "123");
// ViewModel: "我本来就是 IDLE，跳过"
```

**受影响测试：** `hangupCallTest_success_active`、`hangupCallTest_success_held`、`holdCallTest_success`、`resumeCallTest_success`、`outGoingTest`

**修复：** 移除无效的 IDLE→IDLE 步骤，从 IDLE 直接走合法转移。

---

### 2.3 未使用的 Mock 对象

**问题描述：**
```java
// ❌ 从未在任何测试中使用
@Mock
FakeHfpClient fakeHfpClient;
```
Mock 一个 Fake 实现本身就是反模式——单元测试应该 Mock **接口**（`IHfpClient`），而不是 Fake 实现类。

**修复：** 删除 `@Mock FakeHfpClient fakeHfpClient` 和 `import FakeHfpClient`。

---

### 2.4 使用 `CallState.ordinal()` 代替 `RawState` 常量

**问题描述：**
```java
// ❌ 依赖枚举声明顺序，脆弱
capturedCallback.onCallStateChanged(CallState.INCOMING.ordinal(), "123");

// ✅ 依赖 RawState 契约，稳固
capturedCallback.onCallStateChanged(RawState.CALL_STATE_INCOMING, "123");
```

目前 `CallState.INCOMING.ordinal()` = 1 = `RawState.CALL_STATE_INCOMING`，但这是**实现巧合而非接口契约**。如果将来在枚举中间插入新值（如 `RINGING`），`ordinal()` 会变，所有测试将静默给出错误的值。

**修复：** 全部替换为 `RawState.CALL_STATE_XXX` 常量。

---

### 2.5 多余 import

**问题描述：**
```java
import com.example.btphone.client.FakeHfpClient; // 未使用
import androidx.annotation.NonNull;               // 未使用
```

**修复：** 删除未使用的 import。

---

## 3. 优化改进

### 3.1 将 `start()` + `capture` 提到 `@BeforeEach`

**优化前：** 每个需要回调的测试都重复：
```java
viewModel.start();
Mockito.verify(hfpClient, Mockito.atLeastOnce()).registerCallback(callback.capture());
HfpCallback capturedCallback = callback.getValue();
```

**优化后：** 利用 JUnit5 的 `@Nested` 类，把 `start()` 统一到内层类的 `@BeforeEach`：
```java
@Nested
class AfterStartTests {
    private HfpCallback cb;

    @BeforeEach
    void startAndCapture() {
        viewModel.start();
        Mockito.verify(hfpClient).registerCallback(callbackCaptor.capture());
        cb = callbackCaptor.getValue();
    }
    // 所有需要 callback 的测试放在这里
}
```

**好处：**
- 消除几十行重复代码
- 生命周期测试（`initTest`、`startTest`）放在外层，不受 `start()` 影响
- 结构清晰：外层测 ViewModel 骨架，内层测业务逻辑

---

### 3.2 使用 `@Nested` 按功能分组

**优化前：** 所有测试方法扁平排列，44 个方法难以浏览。

**优化后：** 按职责分组为嵌套类：

```
BluetoothPhoneViewModelTest
├── LifecycleTests          (start / stop / 幂等 / 僵尸回调)
└── AfterStartTests
    ├── StateTransitionTests (12 个合法/非法转移)
    ├── ConnectionTests      (连接 / 断连)
    ├── AcceptCallTests      (3 个场景)
    ├── RejectCallTests      (3 个场景)
    ├── HangupCallTests      (4 个场景)
    ├── HoldCallTests        (3 个场景)
    ├── ResumeCallTests      (3 个场景)
    ├── DialTests            (5 个场景)
    └── EndToEndTests        (3 个完整流程)
```

---

### 3.3 命名统一

**优化前：** 混合风格——`acceptCallTest_notConnected`、`rejectCall_success`（缺 Test）、`inComingAcceptTest`
  
**优化后：** 统一使用 `场景描述` 格式（由 `@DisplayName` 提供中文可读名）：
```java
@DisplayName("未连接时报错，不调用 hfpClient")
void notConnected() { ... }

@DisplayName("非 INCOMING 状态报错（在 OUTGOING 状态）")
void notIncoming_inOutgoing() { ... }
```

---

### 3.4 新增覆盖场景

修复后增加了以下原来缺失的测试：

| 新增场景 | 说明 |
|---------|------|
| `illegal_idle_to_active` | 验证非法状态转移被拒绝并设置 errorMessage |
| `duplicate_event_ignored` | 验证去重逻辑：连续发相同状态不更新 |
| `idle_to_outgoing` | IDLE→OUTGOING 基础转移 |
| `outgoing_to_idle` | 拨号取消/失败的回退 |
| `active_to_idle` | 通话主动挂断 |
| `held_to_active` | 保持→恢复 |
| `held_to_idle` | 保持中直接挂断 |
| `disconnected_resets` | 通话中断连：验证强制清理所有状态 |
| `dial_active_hold_resume_hangup` | 完整五步流程端到端 |

---

### 3.5 errorMessage 断言策略优化

**优化前：** 所有 success 测试只断言 `assertNull(errorMessage)`——但初始值就是 null，永远为 true。

**优化后：**
- success 测试主要断言**正面行为**（如 `verify(hfpClient).acceptCall()` 被调用、状态正确转移）
- `assertNull(errorMessage)` 仅作为辅助补充
- 只在 `holdCall` 和 `resumeCall` 的 success 场景保留 null 检查（因为被测代码的 holdCall/resumeCall 成功时没有调用 hfpClient 的方法，能断言的只有"没报错"）

---

## 4. 追问与深度分析

### 4.1 为什么优化后覆盖率反而降低到 44%（39/88）？

#### 短答案

不是测试写差了，而是**之前的覆盖率数字本身就是虚假的**。优化后覆盖率看起来低，是因为**补回了真实的分支覆盖，但暴露了之前没意识到的覆盖空洞**。

#### 详细分析

覆盖率下降有 **三个层面** 的原因：

**原因一：之前"碰巧通过"的测试实际覆盖了更多代码行**

优化前的测试虽然逻辑有错，但由于 `simulateCallStateChanged` 每次都调用 `viewModel.start()`、每次都 `verify(...).registerCallback()`，每次都走到 `handleCallStateChanged` 的各种分支（包括去重 return、非法转移 return），这些"无效操作"反而刷了行覆盖率。

```java
// 优化前：这个方法每次被调用都执行一堆代码
private void simulateCallStateChanged(int rawState, String number) {
    viewModel.start();                    // ← 覆盖了 start() 的 if/return 分支
    Mockito.verify(hfpClient, Mockito.atLeastOnce()).registerCallback(callback.capture());
    callback.getValue().onCallStateChanged(rawState, number);  // ← 可能走到去重/非法分支
}
```

优化后，`start()` + `capture` 只在 `@BeforeEach` 中执行一次，辅助方法精简为一行，覆盖的"无效路径"减少了。

> **本质：优化前的高覆盖率是"量大但不精准"，优化后是"精准但需要刻意补全"。**

**原因二：有些分支确实没有被测试覆盖到**

逐行审查后发现以下未覆盖分支：

| 被测代码位置 | 未覆盖分支 | 说明 |
|-------------|-----------|------|
| `handleConnectionStateChanged` 第 287 行 | `if (!started) return` | stop 后收到连接回调的场景 |
| `handleCallStateChanged` 第 273 行 | `number != null && !number.isEmpty()` 为 false | 状态转移时 number 为 null 或空的场景 |
| `isValidTransition` 第 309 行 | `if (from == null) return true` | 初始值是 IDLE 不是 null，正常流程走不到 |
| `isValidTransition` 各 case 的部分分支 | 如 INCOMING→HELD、ACTIVE→OUTGOING | 之前的非法跳跃反而覆盖了更多 switch case |
| `RawState.toCallState` 第 39-41 行 | `default: return CallState.IDLE` | 未知 rawState 的防御性处理 |

**原因三：Android Studio 覆盖率统计范围**

Android Studio 的 "Run with Coverage" 默认统计**整个 `main` 源代码集**中所有被加载的类。项目中包含：

| 类 | 可执行行数（约） | 测试覆盖 |
|----|-----------------|---------|
| `BluetoothPhoneViewModel.java` | ~50 行 | ✅ 大部分覆盖 |
| `FakeHfpClient.java` | ~45 行 | ❌ **完全未覆盖** |
| `MainActivity.java` | ~55 行 | ❌ **完全未覆盖**（需要 Android 环境） |
| `CallState.java` | ~5 行 | ✅ 覆盖 |
| `RawState.java` | ~12 行 | ✅ 大部分覆盖 |

如果 39/88 是只看 `BluetoothPhoneViewModel` 的数据，那说明 ViewModel 的 88 行可执行代码中有 49 行未覆盖——这个数字虽然偏高，但与原因一和原因二的分析吻合。

> **注意**：如果你是**只选了某个 `@Nested` 子类运行**，而不是运行整个 `BluetoothPhoneViewModelTest` 类，那只有该子类的测试会被执行，覆盖率会大幅偏低。确认方法：右键点击最外层的 `BluetoothPhoneViewModelTest` 类 → "Run with Coverage"。

#### 已修复

针对"原因二"中的覆盖空洞，补充了以下测试：

| 新增测试 | 覆盖的分支 |
|---------|-----------|
| `stop_thenConnectionCallback_ignored` | `handleConnectionStateChanged` 的 `!started` return |
| `non_idle_transition_emptyNumber_keepsOldNumber` | number 为空时不更新号码 |
| `non_idle_transition_nullNumber_keepsOldNumber` | number 为 null 时不更新号码 |
| `illegal_idle_to_held` | `isValidTransition` IDLE case 拒绝 HELD |
| `illegal_incoming_to_held` | `isValidTransition` INCOMING case 拒绝 HELD |
| `illegal_active_to_outgoing` | `isValidTransition` ACTIVE case 拒绝 OUTGOING |
| `unknown_rawState_mappedToIdle` | `RawState.toCallState` 的 default 分支 |

修复后总测试数从 44 增加到 **51**，对 ViewModel 的行覆盖率应显著提升。

> **对于 `FakeHfpClient` 和 `MainActivity` 的覆盖率为 0%**：这是正常的。  
> - `FakeHfpClient` 是 Demo 用的 Fake 实现，单元测试不测它（我们 Mock 的是接口 `IHfpClient`）。  
> - `MainActivity` 是 Android UI 层，纯 JVM 单元测试无法覆盖，需要用 Espresso / Robolectric 做 UI 测试。  
> - 如果只想看 ViewModel 的覆盖率，在 Android Studio 中右键点击 `BluetoothPhoneViewModel.java` → "Show Coverage Data" 过滤查看。

---

### 4.2 为什么状态转移测试中不用 verify hfpClient 的方法？

#### 短答案

因为**状态转移测试和用户操作测试是两类不同职责的测试**，它们验证的目标不同。

#### 详细解释

项目中的测试按照 **被测代码的内部层次** 分为两类：

```
用户操作                   回调驱动
(acceptCall/rejectCall)    (handleCallStateChanged)
      │                         │
      ▼                         ▼
┌─ hfpClient.xxx() ─┐   ┌─ 状态转移 + LiveData ─┐
│  dial()            │   │  IDLE → INCOMING       │
│  acceptCall()      │   │  INCOMING → ACTIVE     │
│  rejectCall()      │   │  ...                   │
│  hangupCall()      │   │                        │
└────────────────────┘   └────────────────────────┘
```

**第一类：用户操作测试（AcceptCallTests / RejectCallTests / DialTests 等）**

验证的是：**当用户触发操作时，ViewModel 是否正确地调用了 hfpClient 的方法**。

```java
// AcceptCallTests.success
Mockito.when(hfpClient.isConnected()).thenReturn(true);
driveToIncoming("138");
viewModel.acceptCall();
Mockito.verify(hfpClient).acceptCall();  // ← 关键：验证 hfpClient 是否被调用
```

这里的 `verify` 是有意义的，因为被测代码 (`acceptCall()`) 的核心职责就是**在校验通过后调用 `hfpClient.acceptCall()`**。

**第二类：状态转移测试（StateTransitionTests）**

验证的是：**当底层蓝牙回调到达时，ViewModel 的状态机是否正确地更新了 LiveData**。

```java
// StateTransitionTests.incoming_to_active
driveToIncoming("138");
cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");
assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());  // ← 关键：验证状态变化
```

这里没有调用 `viewModel.acceptCall()`，而是**直接通过回调模拟底层蓝牙协议栈推送状态变化**。在这条路径上，ViewModel 的 `handleCallStateChanged` 方法只做了三件事：
1. 校验 started
2. 校验状态转移合法性
3. 更新 LiveData

它**根本没有调用 hfpClient 的任何方法**（看源码第 253-276 行），所以 `verify` 在这里没有被验证的目标。

#### 为什么要分开测？

这是**单一职责原则在测试中的体现**：

| 测试类型 | 触发方式 | 被测逻辑 | 核心断言 |
|---------|---------|---------|---------|
| 用户操作测试 | `viewModel.acceptCall()` | 前置校验 → 调用 hfpClient | `verify(hfpClient).acceptCall()` |
| 状态转移测试 | `cb.onCallStateChanged(...)` | 状态合法性 → 更新 LiveData | `assertEquals(CallState.ACTIVE, ...)` |
| 完整流程测试 | 两者结合 | 操作 → 回调 → 状态变化 | verify + assertEquals 都有 |

如果在状态转移测试中也加上 `verify`，就会让一个测试同时验证两层逻辑，当测试失败时更难定位问题出在哪一层。

#### 完整流程测试中两者都有

在 `EndToEndTests` 中，**两种断言方式是结合使用的**：

```java
// EndToEndTests.incomingCall_accept_hangup
viewModel.acceptCall();
Mockito.verify(hfpClient).acceptCall();          // ← verify：操作层
cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");
assertEquals(CallState.ACTIVE, ...);              // ← assertEquals：状态层
```

这就是为什么分层测试 + 端到端测试的组合能提供最佳覆盖和定位能力。

#### 总结

> **状态转移测试不用 `verify`，不是疏忽，而是职责分离。**  
> 状态转移测试关注"状态机逻辑是否正确"，用户操作测试关注"是否正确委托给 hfpClient"，  
> 端到端测试把两者串起来验证完整流程。

---

## 5. 最终结果

| 指标 | 修复前（初始版本） | 第一轮修复 | 第二轮补全覆盖 |
|------|------------------|-----------|--------------|
| 总测试数 | 26 | 44 | **51** |
| 通过 | 19 | 44 | **51** |
| 失败 | 7 | 0 | **0** |
| 通过率 | 73% | 100% | **100%** |
| 测试结构 | 扁平 | `@Nested` 分组 | `@Nested` 分组 |
| 状态驱动 | 非法跳跃 | 合法路径 | 合法路径 |
| 常量使用 | `ordinal()` | `RawState.XXX` | `RawState.XXX` |
| 分支覆盖 | 虚高（碰巧覆盖） | 有空洞 | **补全边界分支** |

---

## 6. 关键经验总结

### 经验 1：状态机测试必须走合法路径

> 测试状态机时，不能直接"传送"到目标状态，必须一步步经过合法转移。  
> 否则防御性校验会拒绝你的操作，测试在错误的前提下运行。

```java
// ❌ "传送门"式——被状态机拒绝
cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");  // IDLE → ACTIVE 非法

// ✅ "走楼梯"式——每步合法
cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, "138"); // IDLE → INCOMING ✓
cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");   // INCOMING → ACTIVE ✓
```

### 经验 2："碰巧通过"比"明确失败"更危险

> 如果测试在错误的前提下碰巧通过，它给你虚假的安全感。  
> 当被测代码真的出 bug 时，这些"碰巧通过"的测试不会报警。

### 经验 3：依赖契约而非巧合

> `CallState.INCOMING.ordinal()` 恰好等于 `RawState.CALL_STATE_INCOMING`，  
> 但这是声明顺序的巧合，不是接口保证。使用 `RawState` 常量才是正确的。

### 经验 4：JUnit5 `@Nested` 是组织大型测试的利器

> `@Nested` 让你把不同上下文（"未 start"与"已 start"）放在不同类中，  
> 每个类有自己的 `@BeforeEach`，不互相干扰，结构清晰。

### 经验 5：LiveData 测试三板斧

> 纯 JVM 环境下测试 LiveData 必须做三件事：
> 1. `ArchTaskExecutor.setDelegate(...)` —— 替换主线程检查
> 2. 同步 Executor (`Runnable::run`) —— 替换线程调度
> 3. `@AfterEach` 还原 —— 避免污染其他测试

### 经验 6：高覆盖率 ≠ 高质量测试

> 覆盖率只衡量"代码是否被执行过"，不衡量"执行时断言是否有效"。  
> 之前的测试覆盖率看起来更高，但很多行是被"无效操作"碰巧覆盖的，  
> 没有对应的断言来验证正确性。**有效断言的覆盖 > 无断言的覆盖。**

### 经验 7：测试分层——verify 和 assertEquals 各司其职

> - **`verify`** 验证"是否调用了外部依赖"——适用于测试用户操作（`acceptCall` → `hfpClient.acceptCall()`）  
> - **`assertEquals`** 验证"内部状态是否正确"——适用于测试回调驱动的状态转移  
> - 两者在端到端测试中结合使用，在单元测试中按职责分开  
> - 混用会让测试失败时难以定位：到底是调用出了问题还是状态出了问题？
