# 蓝牙电话主题：JUnit5 + Mockito 常用接口、注解、流程、思想

> 目标：在车机环境下（蓝牙电话/HFP/PBAP/通话状态）用 **JUnit5 + Mockito** 写“高覆盖率、可维护”的 Java 层单元测试。  
> 重点：**把框架依赖隔离**、用 **回调驱动** 测异步与状态机、用 **参数化测试** 把状态组合覆盖全。

---

## 零、先用“大白话”把蓝牙电话模块拆开（你在测什么？）

蓝牙电话模块在车机里看起来很复杂，但如果把它拆成“输入 → 决策 → 输出”，就很好写测试。

### 1) 输入（事件从哪里来）

- **蓝牙连接事件**：连接 / 断开 / 设备切换
- **通话事件**：来电 / 去电 / 接听 / 挂断 / 保持 / 恢复 / 多方
- **数据事件**：电话簿同步完成、联系人命中、通话记录更新
- **系统事件**：音频焦点得失、权限变化、服务重启

这些输入在代码里通常以两种形式出现：
- **回调**（Bluetooth profile callback、listener）
- **轮询/查询**（主动查询通话列表、联系人）

### 2) 决策（模块“脑子”在做什么）

核心就是两类：
- **状态机**：当前处于 IDLE/INCOMING/ACTIVE/HELD…，收到新事件怎么转移？
- **策略/规则**：多设备优先级、音频路由、自动接听/拒接、异常降级

### 3) 输出（你需要断言的东西）

- **对外调用**：是否 dial/accept/hangup、是否请求/释放音频焦点、是否 route 音频
- **对 UI 的状态输出**：当前显示来电、来电号码、联系人名、通话计时、设备名等
- **资源释放**：stop/unbind 时是否 unregister callback、释放焦点、清理缓存

> 所以你在单元测试里最应该断言的是：**状态机转移是否正确 + 关键副作用是否发生/不发生**。

---

## 一、蓝牙电话模块单测的核心思想（先讲本质）

- **思想 1：蓝牙电话 = 状态机 + 事件流**
  - 你要测的不是“调用了某个蓝牙 API”，而是：**事件序列**发生时，模块状态如何变化、对外输出什么行为。

- **思想 2：所有 Android/系统依赖都必须可替换**
  - `BluetoothAdapter` / `BluetoothHeadsetClient` / `AudioManager` / `Telecom` 等都属于外部依赖。
  - 在 JVM 单测里：不要直接依赖它们；通过接口封装（Wrapper/Adapter）替换为 mock/fake。

- **思想 3：高覆盖率来自“异常/边界/时序”**
  - 只测正常流程覆盖率很快到瓶颈。
  - 真正冲到 80%+ 靠：断连重连、回调失序、重复事件、权限缺失、空号码、超时等分支。

---

## 二、蓝牙电话常见“可测接口边界”（建议你在业务代码里形成的抽象）

> 下列接口不是 Android 官方的，而是你应该在项目中建立的“测试缝隙”。  
> 单元测试中，基本都 mock 这些接口，而不是 mock Android 具体类。

### 1) 蓝牙电话能力封装（HFP Client）

```java
public interface IHfpClient {
    boolean isConnected();
    void connect();
    void disconnect();

    void registerCallback(HfpCallback callback);
    void unregisterCallback(HfpCallback callback);

    boolean dial(String number);
    boolean acceptCall();
    boolean rejectCall();
    boolean hangupCall();
}

public interface HfpCallback {
    void onCallStateChanged(int rawState, String number);
    void onConnectionStateChanged(boolean connected, String deviceName);
}
```

### 2) 电话簿/通话记录（PBAP/CallLog）数据层封装

```java
public interface IContactRepository {
    List<Contact> queryContacts();
    String findDisplayNameByNumber(String number);
}

public interface ICallLogRepository {
    List<CallLogItem> queryRecent(int limit);
}
```

### 3) 音频焦点/路由封装

```java
public interface IAudioController {
    boolean requestCallAudioFocus();
    void abandonCallAudioFocus();
    void routeToBluetooth();
    void routeToSpeaker();
}
```

### 4) 时间与线程（控制异步）

```java
public interface Clock {
    long elapsedRealtime();
}
```

执行器建议注入：
- `Executor`（生产用线程池，测试用 `Runnable::run` 同步执行）

---

## 三、车机蓝牙电话的“高价值用例矩阵”（照着写覆盖率会涨得很快）

> 这部分是“贴合实际”的关键：你不是为了覆盖率而测，而是把真实车机问题变成可重复的单测。

### 1) 事件序列用例（最重要）

```
用例编号 │ 事件序列（Given → When → Then）                              │ 主要断言点
────────┼──────────────────────────────────────────────────────────────┼────────────────────────────
S1      │ 已连接 → 来电 → 接听 → 通话中 → 挂断                          │ 状态 INCOMING→ACTIVE→IDLE；音频焦点请求/释放
S2      │ 已连接 → 来电 → 断连（接听前）                               │ 立刻回到 IDLE；清理来电 UI；释放焦点（如果已申请）
S3      │ 已连接 → 通话中 → 断连                                       │ 通话结束/降级；释放焦点；避免 NPE
S4      │ 已连接(A设备) → 来电 → 切换到 B设备                           │ 设备名更新；是否允许切换/拒绝切换；路由策略正确
S5      │ 已连接 → 重复上报同一状态（INCOMING 连续两次）                │ 去重：状态不重复通知/不重复请求焦点
S6      │ 已连接 → 回调失序（先 ACTIVE 再 INCOMING）                    │ 兜底：丢弃/纠正；不崩溃；最终状态合理
S7      │ 已连接 → 拨号(号码非法/空)                                   │ 拒绝拨号；不调用 hfp.dial；输出错误状态/提示
S8      │ 已连接 → 来电 → 音频焦点请求失败 → 仍接听 or 拒绝接听（按需求）│ 按需求断言：是否仍 accept；是否走扬声器兜底
```

### 2) 分支覆盖“补刀清单”（冲到 80% 的关键）

- **号码处理**：null/空/短号/带空格括号/国家码（+86）
- **联系人匹配**：命中/未命中/多联系人同号/查询异常
- **通话记录**：空列表/查询异常/重复记录去重
- **资源释放**：`start()` 重复调用、`stop()` 重复调用、stop 后再来回调（应忽略）

---

## 三、JUnit5 常用注解/机制（适配状态机测试非常重要）

### 1) 生命周期注解

- `@Test`
- `@BeforeEach` / `@AfterEach`
- `@Nested`：按“场景/状态”分组（极其推荐）
- `@DisplayName`：用例名称可读

### 2) 参数化测试（蓝牙电话的覆盖率加速器）

蓝牙电话最常见的是“枚举/映射/状态组合”，非常适合参数化：
- raw HFP state → 内部 CallState
- 连接状态 → UI/音频策略
- 多设备优先级规则

```java
@ParameterizedTest
@CsvSource({
    "RAW_INCOMING,INCOMING",
    "RAW_ACTIVE,ACTIVE",
    "RAW_HELD,HELD",
    "RAW_TERMINATED,IDLE"
})
void mapRawState_shouldReturnExpected(RawState raw, CallState expected) {
    assertEquals(expected, CallStateMapper.map(raw));
}
```

### 3) 常用断言

- `assertEquals / assertTrue / assertFalse / assertThrows / assertAll`

---

## 四、Mockito 常用注解/接口/写法（蓝牙电话场景的高频用法）

### 1) JUnit5 启用 Mockito

- `@ExtendWith(MockitoExtension.class)`

### 2) 常用注解

- `@Mock`：mock 外部依赖（IHfpClient、IAudioController、Repository）
- `@InjectMocks`：把依赖注入被测类（前提：被测类可构造注入）
- `@Captor`：捕获 callback / listener（蓝牙电话必用）

### 3) 常用 API（按场景）

#### A. stub 返回值 / 异常

```java
when(hfp.isConnected()).thenReturn(true);
when(audio.requestCallAudioFocus()).thenReturn(true);
when(contacts.findDisplayNameByNumber("13800138000")).thenReturn("张三");

when(callLog.queryRecent(10)).thenThrow(new RuntimeException("db fail"));
```

#### B. 捕获回调，然后手动驱动事件（蓝牙电话的核心技巧）

```java
@Captor ArgumentCaptor<HfpCallback> cbCaptor;

@Test
void incomingCall_shouldUpdateStateAndRequestAudioFocus() {
    manager.start(); // 内部 registerCallback
    verify(hfp).registerCallback(cbCaptor.capture());
    HfpCallback cb = cbCaptor.getValue();

    // 手动触发“来电”事件
    cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");

    assertEquals(CallState.INCOMING, manager.getState());
    verify(audio).requestCallAudioFocus();
}
```

#### C. 顺序验证（必须先拿音频焦点再接听）

```java
InOrder inOrder = inOrder(audio, hfp);
inOrder.verify(audio).requestCallAudioFocus();
inOrder.verify(hfp).acceptCall();
```

#### D. 验证“不发生”

```java
verify(hfp, never()).dial(anyString());
verify(audio, never()).routeToSpeaker();
verifyNoInteractions(callLog);
```

---

## 五、推荐测试流程（从 0 到高覆盖率的写法套路）

### Step 1：先把被测对象划分“层”

蓝牙电话模块建议把以下三层分开（分开后单测会非常容易）：

```
业务决策/状态机层  ← 单元测试主战场（80%覆盖率主要来自这里）
Repository/适配层  ← 轻量测（mock 框架依赖或用 fake）
Android/系统调用层 ← 尽量薄（单测不强求，必要时 Robolectric/集成测试）
```

### Step 2：为每个“外部世界”建立接口

外部世界包括：
- 蓝牙（HFP client）
- 音频（Audio focus/route）
- 数据（联系人/通话记录）
- 时间与线程（Clock/Executor）

只要这些都能替换，你的业务类就能在 JVM 里测。

### Step 3：按“事件序列”写测试（而不是按方法写测试）

蓝牙电话最常见的事件序列：
- 连接 → 来电 → 接听 → 通话中 → 挂断 → 断连
- 来电 → 断连（在接听前）→ 进入降级/清理逻辑
- 通话中 → 多设备切换 → 音频路由变化
- 重复回调：同一个状态上报两次（应去重）

示例：

```java
@Test
void incoming_thenDisconnect_shouldResetToIdle() {
    manager.start();
    verify(hfp).registerCallback(cbCaptor.capture());
    HfpCallback cb = cbCaptor.getValue();

    cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");
    assertEquals(CallState.INCOMING, manager.getState());

    cb.onConnectionStateChanged(false, "DeviceA");
    assertEquals(CallState.IDLE, manager.getState());
    verify(audio).abandonCallAudioFocus();
}
```

### Step 4：用参数化测试覆盖状态映射与边界

覆盖率提升最快的点：
- raw state 映射（switch/case 分支多）
- 号码规范化
- 联系人匹配规则
- 多设备优先级规则

### Step 5：补齐“异常 + 资源释放”分支（覆盖率冲刺）

典型异常分支清单（建议逐条补）：
- `dial("")` / `dial(null)` 号码非法
- `requestAudioFocus` 失败（是否仍接听？是否降级？）
- `Repository` 抛异常（联系人查询失败）
- 回调失序（先 ACTIVE 再 INCOMING）
- 重复注册/重复解绑回调
- `stop()` 时是否正确清理（`unregisterCallback`、释放音频焦点）

---

## 六、给你一份“可直接复制”的 @Nested 场景化测试骨架（推荐写法）

> 作用：让测试像需求文档一样分组，未来维护时非常省心。

```java
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.Executor;

@ExtendWith(MockitoExtension.class)
class BluetoothPhoneManagerTest {

    @Mock IHfpClient hfp;
    @Mock IAudioController audio;
    @Mock IContactRepository contacts;
    @Mock ICallLogRepository callLog;

    @Captor ArgumentCaptor<HfpCallback> hfpCallbackCaptor;

    private Executor directExecutor;
    private BluetoothPhoneManager manager;

    @BeforeEach
    void setUp() {
        directExecutor = Runnable::run; // 同步执行，避免异步不稳定
        manager = new BluetoothPhoneManager(hfp, audio, contacts, callLog, directExecutor);
    }

    private HfpCallback startAndCaptureCallback() {
        manager.start();
        verify(hfp).registerCallback(hfpCallbackCaptor.capture());
        return hfpCallbackCaptor.getValue();
    }

    @Nested
    @DisplayName("来电场景")
    class IncomingCall {

        @Test
        @DisplayName("已连接 + 来电 -> 状态变为 INCOMING，并请求音频焦点")
        void connected_incoming_shouldRequestAudioFocus() {
            when(hfp.isConnected()).thenReturn(true);
            when(audio.requestCallAudioFocus()).thenReturn(true);

            HfpCallback cb = startAndCaptureCallback();
            cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");

            Assertions.assertEquals(CallState.INCOMING, manager.getState());
            verify(audio).requestCallAudioFocus();
        }

        @Test
        @DisplayName("来电后断连 -> 回到 IDLE，并释放资源")
        void incoming_thenDisconnect_shouldReset() {
            when(hfp.isConnected()).thenReturn(true);
            when(audio.requestCallAudioFocus()).thenReturn(true);

            HfpCallback cb = startAndCaptureCallback();
            cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");
            cb.onConnectionStateChanged(false, "DeviceA");

            Assertions.assertEquals(CallState.IDLE, manager.getState());
            verify(audio).abandonCallAudioFocus();
        }
    }

    @Nested
    @DisplayName("资源释放")
    class ResourceRelease {

        @Test
        @DisplayName("stop() -> unregister callback + abandon audio focus")
        void stop_shouldUnregisterAndRelease() {
            HfpCallback cb = startAndCaptureCallback();

            manager.stop();

            verify(hfp).unregisterCallback(cb);
            verify(audio).abandonCallAudioFocus();
        }

        @Test
        @DisplayName("stop() 后再收到回调 -> 忽略，不改变状态")
        void callbackAfterStop_shouldBeIgnored() {
            HfpCallback cb = startAndCaptureCallback();
            manager.stop();

            cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");
            Assertions.assertEquals(CallState.IDLE, manager.getState());
        }
    }
}
```

你可以把这份骨架直接套到你项目里的某个 `Manager/Controller` 上，然后按“用例矩阵”往里填用例。

---

## 七、最贴近车机实战的 8 个“必写”用例（每个都能贡献很多覆盖率）

### 1) 去重：重复 INCOMING 不重复申请音频焦点

```java
@Test
void duplicateIncoming_shouldNotRequestAudioFocusTwice() {
    when(audio.requestCallAudioFocus()).thenReturn(true);
    HfpCallback cb = startAndCaptureCallback();

    cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");
    cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");

    verify(audio, times(1)).requestCallAudioFocus();
}
```

### 2) 回调失序：先 ACTIVE 再 INCOMING（不崩溃 + 最终状态合理）

> 车机现场常见：底层上报顺序偶发错乱。单测至少要保证“不崩溃”，再按产品规则决定“纠正/忽略”。

```java
@Test
void outOfOrderCallback_shouldNotCrash() {
    HfpCallback cb = startAndCaptureCallback();
    cb.onCallStateChanged(RawState.RAW_ACTIVE, "13800138000");
    cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");
    assertNotNull(manager.getState());
}
```

### 3) 音频焦点失败：按需求兜底（仍接听 or 改扬声器 or 拒绝）

```java
@Test
void acceptCall_whenAudioFocusFailed_shouldFollowPolicy() {
    when(audio.requestCallAudioFocus()).thenReturn(false);

    manager.acceptIncomingCall();

    // 下面三种断言选其一（取决于你产品策略）
    // verify(hfp).acceptCall();
    // verify(audio).routeToSpeaker();
    // verify(hfp, never()).acceptCall();
}
```

### 4) 号码非法：dial 不应下发到底层

```java
@Test
void dial_withEmptyNumber_shouldNotCallHfp() {
    manager.dial("");
    verify(hfp, never()).dial(anyString());
}
```

### 5) 联系人查询异常：不影响主流程（显示号码/Unknown）

```java
@Test
void incoming_whenContactQueryThrows_shouldFallbackToNumber() {
    when(contacts.findDisplayNameByNumber(anyString()))
            .thenThrow(new RuntimeException("pbap not ready"));
    HfpCallback cb = startAndCaptureCallback();
    cb.onCallStateChanged(RawState.RAW_INCOMING, "13800138000");

    assertEquals("13800138000", manager.getIncomingNumber());
}
```

### 6) 多设备：设备名更新与优先级策略

```java
@Test
void deviceSwitch_shouldUpdateDeviceName() {
    HfpCallback cb = startAndCaptureCallback();
    cb.onConnectionStateChanged(true, "DeviceA");
    assertEquals("DeviceA", manager.getConnectedDeviceName());

    cb.onConnectionStateChanged(true, "DeviceB");
    assertEquals("DeviceB", manager.getConnectedDeviceName());
}
```

### 7) stop() 幂等：重复 stop 不崩溃、不重复释放导致异常

```java
@Test
void stop_calledTwice_shouldBeSafe() {
    startAndCaptureCallback();
    manager.stop();
    manager.stop();
    // 不抛异常即通过；必要时验证 unregister 只调用一次（看实现）
}
```

### 8) 接听顺序：必须先请求焦点再 accept（用 InOrder）

```java
@Test
void accept_shouldRequestFocusBeforeAccept() {
    when(audio.requestCallAudioFocus()).thenReturn(true);
    manager.acceptIncomingCall();

    InOrder inOrder = inOrder(audio, hfp);
    inOrder.verify(audio).requestCallAudioFocus();
    inOrder.verify(hfp).acceptCall();
}
```

---

## 八、车机/蓝牙电话单测最常见困难（与解决思路）（补充更贴合实际的解释）

- **困难 1：Android 类太重、final/static 多**
  - **解决**：Wrapper 抽象优先；必要时使用 `mockito-inline` 或 `mockStatic()`（慎用）

- **困难 2：异步回调时序不稳定**
  - **解决**：用 `ArgumentCaptor` 捕获回调，测试里手动触发；把线程池注入为 `Runnable::run`

- **困难 3：状态组合爆炸**
  - **解决**：参数化测试 + 场景分组 `@Nested`；先测最小闭环状态机，再逐步补边界

---

## 九、一句话总结

蓝牙电话模块想用 JUnit5 + Mockito 做到高覆盖率：  
**关键不是 mock 蓝牙 API，而是把“状态机/决策逻辑”抽出来，让测试用回调驱动事件序列，然后用参数化覆盖分支与边界。**

