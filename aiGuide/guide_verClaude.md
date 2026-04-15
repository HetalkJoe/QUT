# question
车机环境下，对于某个模块来说（比如蓝牙电话），实现高覆盖率的java层单元测试（80%以上），具体需要哪些技术栈，哪些知识点，如果我想学习并应用在工作中

# Answer from Claude

---

# 第一部分：核心 / 本质思路

> 这部分不讲"工具清单"，而是讲**为什么车机 Java 层单测难做到 80%**的底层原因，以及**解决问题的根本思维模型**。

---

## 一、根本矛盾：一句话定义问题

车机 Java 层单元测试的核心矛盾是：

> **你的业务逻辑和 Android / 车机框架像水泥一样浇筑在一起，分不开就测不了。**

80% 覆盖率不是"多写几个 @Test 方法"就能达到的。本质上是一个**架构问题**，不是测试技术问题。

### 类比理解

想象你要检测一栋楼的电线是否合格：
- 如果电线是**明线**（可以拆下来单独检测）→ 容易测
- 如果电线是**浇在混凝土里的暗线**（和墙体融为一体）→ 不砸墙就测不了

车机 Java 代码的现状通常就是"暗线"——业务逻辑和 `BluetoothAdapter`、`Context`、`Handler`、`ContentResolver` 等 Android API 混在一起，想在 JVM 上跑测试，根本实例化不了这些类。

---

## 二、解题的三层思维模型

实现 80%+ 覆盖率，本质上需要依次解决三层问题：

```
┌─────────────────────────────────────────────────┐
│  第3层：测试编写能力                               │
│  （会用 JUnit + Mockito + Robolectric 写测试）     │
├─────────────────────────────────────────────────┤
│  第2层：测试策略设计                               │
│  （知道测什么、怎么分类、优先级如何排）              │
├─────────────────────────────────────────────────┤
│  第1层：代码可测试性                               │
│  （代码结构允许被测试——这是地基）                   │
└─────────────────────────────────────────────────┘
```

**绝大多数团队卡在第1层**——不是不会写测试，而是代码根本没法测。

### 第1层详解：代码可测试性（地基）

核心原则只有一条：

> **任何外部依赖，都可以被替换。**

具体展开为三个操作：

| 操作 | 含义 | 举例 |
|------|------|------|
| **抽接口** | 把"直接调用系统 API"改为"调用自定义接口" | `BluetoothAdapter.getDefaultAdapter()` → `IBluetoothProvider.getAdapter()` |
| **注入依赖** | 把"类内部 new 对象"改为"构造函数传入" | `new CallLogManager()` → 构造函数接收 `ICallLogManager` |
| **分层隔离** | 把"一个类干所有事"拆成"每层只管自己的事" | `BluetoothPhoneService` 拆成：状态管理 / 数据访问 / 框架交互 三层 |

这三个操作做完，**80% 的代码就变成了"纯 Java 逻辑"**，可以直接在 JVM 上测，不需要 Android 设备。

### 第2层详解：测试策略设计

不是所有代码都值得冲覆盖率。车机蓝牙电话模块中：

**高价值目标（必须覆盖）**：
- 通话状态机（状态流转逻辑）
- 数据转换层（号码格式化、联系人匹配、通话记录解析）
- 业务决策层（多设备优先级、自动接听策略、音频路由选择）
- 异常恢复逻辑（断连重连、超时处理、回调失序处理）

**低价值目标（可以放宽）**：
- Android Framework 的薄封装层（纯透传代码）
- UI 绑定代码（数据到视图的简单映射）
- 一次性初始化代码

### 第3层详解：测试编写能力

这一层是"术"——具体的工具和写法。掌握以下工具链即可应付 95% 的场景：

```
JUnit 4        → 测试的骨架
Mockito        → 替换外部依赖的瑞士军刀
Robolectric    → 在 JVM 上模拟 Android 环境
Truth          → 更可读的断言
JaCoCo         → 覆盖率度量
```

---

## 三、一个关键认知：Mock 不是万能的

很多人学完 Mockito 就觉得万事大吉——"什么都 mock 一下不就行了？"

**错。** 过度 mock 会导致：
- 测试代码比业务代码还复杂
- 重构时测试全部失效（因为 mock 绑定了内部实现细节）
- 测试通过了但上车就崩（因为你 mock 掉了真正的 bug 来源）

正确的做法是**分层使用不同的替身策略**：

```
             真实程度 ←───────────────────→ 隔离程度
             
Real Object ────── Fake ────── Stub ────── Mock
   ↑                ↑            ↑            ↑
   │                │            │            │
  状态机          内存数据库    固定返回值    验证调用
 (自己的类)     (替代真实DB)   (系统API桩)  (交互校验)
```

**车机场景的经验法则**：
- **你自己写的类** → 尽量用 Real Object 或 Fake
- **Android 系统 API** → 用 Mock 或 Robolectric Shadow
- **跨进程 Binder 调用** → 必须 Mock
- **时间、线程** → 用可控替身（FakeClock, DirectExecutor）

---

## 四、车机环境的特殊挑战（其他环境没有的）

车机不是手机，它有几个独特的测试挑战：

| 挑战 | 原因 | 应对 |
|------|------|------|
| **系统级 API 多** | 蓝牙、电话、音频都是 system API，需要系统权限 | 接口抽象 + Mock |
| **跨进程通信多** | AIDL / Binder / ServiceConnection 是家常便饭 | 将 Binder 调用封装成 Repository |
| **事件驱动为主** | 来电、挂断、蓝牙断连都是异步回调 | 把事件处理逻辑与框架回调解耦 |
| **状态机复杂** | 通话状态 × 蓝牙连接状态 × 多设备 = 状态爆炸 | 显式建模状态机，逐状态测试 |
| **车规约束** | 可能无法用最新的依赖注入框架（如 Hilt） | 手动构造注入，不依赖复杂 DI 框架 |
| **AOSP 定制** | 车厂可能魔改了 Framework 层 | 抽象层隔离定制部分 |

---

# 第二部分：实际分析 / 建议

> 这部分给出**可直接落地的技术栈、学习路径和实战方法**。

---

## 一、完整技术栈全景图

```
┌─────────────────── 车机 Java 层单元测试技术栈 ────────────────────┐
│                                                                    │
│  ┌──────────── 测试框架层 ────────────┐                            │
│  │  JUnit 4 / 5     测试骨架          │                            │
│  │  Mockito 3+      Mock / Stub       │                            │
│  │  Truth / AssertJ  可读断言          │                            │
│  │  Robolectric 4+   JVM 上跑 Android │                            │
│  └────────────────────────────────────┘                            │
│                                                                    │
│  ┌──────────── 覆盖率 & 质量 ─────────┐                            │
│  │  JaCoCo           覆盖率统计       │                            │
│  │  Gradle Task      构建 & 报告      │                            │
│  │  SonarQube (可选)  质量门禁        │                            │
│  └────────────────────────────────────┘                            │
│                                                                    │
│  ┌──────────── 架构支撑层 ────────────┐                            │
│  │  依赖注入 (手动构造注入)            │                            │
│  │  接口抽象 + Wrapper 模式           │                            │
│  │  Repository 模式                   │                            │
│  │  状态机模式                        │                            │
│  │  FakeClock / DirectExecutor        │                            │
│  └────────────────────────────────────┘                            │
│                                                                    │
│  ┌──────────── 车机专项知识 ──────────┐                            │
│  │  Bluetooth HFP / PBAP 协议基础     │                            │
│  │  Android Telecom 框架              │                            │
│  │  AudioManager / AudioFocus         │                            │
│  │  AIDL / Binder / ServiceConnection │                            │
│  │  CarPropertyManager (可选)         │                            │
│  └────────────────────────────────────┘                            │
│                                                                    │
└────────────────────────────────────────────────────────────────────┘
```

---

## 二、每个技术栈要学到什么程度

### 1. JUnit 4（必学 · 1~2天掌握核心）

必须会的：
- `@Test`, `@Before`, `@After`, `@BeforeClass`, `@AfterClass`
- `@Rule`（如 `ExpectedException`, `TemporaryFolder`）
- 参数化测试 `@RunWith(Parameterized.class)`
- 测试命名规范：`methodName_scenario_expectedBehavior`

车机场景示例：
```java
@Test
public void parsePhoneNumber_withCountryCode_shouldReturnFormattedNumber() {
    String result = PhoneNumberUtils.parse("+8613800138000");
    assertThat(result).isEqualTo("138-0013-8000");
}

@Test
public void parsePhoneNumber_withNull_shouldReturnEmptyString() {
    String result = PhoneNumberUtils.parse(null);
    assertThat(result).isEmpty();
}
```

### 2. Mockito（必学 · 3~5天深入掌握）

**基础能力**（必须熟练）：
```java
// 创建 mock
IBluetoothRepository btRepo = mock(IBluetoothRepository.class);

// stub 返回值
when(btRepo.isConnected()).thenReturn(true);
when(btRepo.getConnectedDevices()).thenReturn(Arrays.asList(device1, device2));

// stub 异常
when(btRepo.dial("")).thenThrow(new IllegalArgumentException());

// 验证调用
verify(btRepo).dial("13800138000");
verify(btRepo, never()).disconnect();
verify(btRepo, times(2)).getCallState();
```

**进阶能力**（解决车机复杂场景）：
```java
// ArgumentCaptor — 捕获回调参数
ArgumentCaptor<BluetoothCallback> captor = ArgumentCaptor.forClass(BluetoothCallback.class);
verify(btRepo).registerCallback(captor.capture());
BluetoothCallback callback = captor.getValue();
// 手动触发回调，模拟蓝牙事件
callback.onCallStateChanged(BluetoothCall.STATE_INCOMING, "13800138000");

// Answer — 模拟异步回调
doAnswer(invocation -> {
    Callback cb = invocation.getArgument(0);
    cb.onSuccess(mockContactList);
    return null;
}).when(contactRepo).loadContacts(any());

// InOrder — 验证调用顺序
InOrder inOrder = inOrder(audioManager, btRepo);
inOrder.verify(audioManager).requestAudioFocus(any());
inOrder.verify(btRepo).acceptCall();
```

### 3. Robolectric（必学 · 3~5天掌握核心）

它解决什么问题：让你**不启动手机/车机**就能跑涉及 Android API 的代码。

必须会的：
```java
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30) // 对应车机 Android 版本
public class BluetoothPhoneServiceTest {
    
    @Test
    public void sendBroadcast_bluetoothConnected_shouldUpdateState() {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        intent.putExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, 
                        BluetoothAdapter.STATE_CONNECTED);
        
        // Robolectric 可以模拟广播发送
        context.sendBroadcast(intent);
        
        // 用 ShadowLooper 推进消息队列
        ShadowLooper.idleMainLooper();
        
        assertThat(manager.isBluetoothConnected()).isTrue();
    }
}
```

关键 Shadow 类（车机常用）：
- `ShadowLooper` — 控制 Handler 消息处理时机
- `ShadowBluetoothAdapter` — 模拟蓝牙状态
- `ShadowAudioManager` — 模拟音频焦点
- `ShadowContentResolver` — 模拟内容查询
- `ShadowApplication` — 模拟广播注册

### 4. Truth（推荐 · 1天掌握）

比 JUnit 原生断言可读性好得多：
```java
// JUnit 原生 → 不够直观
assertEquals(3, callList.size());
assertTrue(callList.contains(call1));

// Truth → 读起来像自然语言
assertThat(callList).hasSize(3);
assertThat(callList).contains(call1);
assertThat(callState).isEqualTo(CALL_STATE_ACTIVE);
assertThat(phoneNumber).startsWith("+86");
assertThat(contacts).isEmpty();
```

### 5. JaCoCo（必学 · 1天配置）

Gradle 配置示例：
```groovy
apply plugin: 'jacoco'

jacoco {
    toolVersion = "0.8.8"
}

task jacocoTestReport(type: JacocoReport, dependsOn: 'testDebugUnitTest') {
    reports {
        xml.required = true
        html.required = true
    }
    
    def fileFilter = [
        '**/R.class',
        '**/R$*.class',
        '**/BuildConfig.*',
        '**/Manifest*.*',
        '**/*_Factory.*',       // Dagger 生成代码
        '**/*_MembersInjector.*'
    ]
    
    classDirectories.setFrom(files(
        fileTree(dir: "${buildDir}/intermediates/javac/debug", excludes: fileFilter)
    ))
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(files("${buildDir}/jacoco/testDebugUnitTest.exec"))
}
```

核心指标理解：
- **Line Coverage**（行覆盖）：最直观，一般就看这个
- **Branch Coverage**（分支覆盖）：if/else/switch 的每个分支是否都走到了
- **Method Coverage**（方法覆盖）：每个方法是否被调用过

80% 覆盖率建议基线：行覆盖 80%，分支覆盖 70%。

---

## 三、必须掌握的设计模式与知识点

### 1. 依赖注入（手动构造注入）

车机项目通常不用 Dagger/Hilt（太重、系统应用兼容性差），用**手动构造注入**最实际：

**改造前**（不可测）：
```java
public class CallManager {
    private BluetoothHeadsetClient mClient;
    private AudioManager mAudioManager;
    
    public CallManager(Context context) {
        // 直接依赖系统API，无法替换
        mClient = BluetoothAdapter.getDefaultAdapter()
                    .getProfileProxy(...);
        mAudioManager = (AudioManager) context
                    .getSystemService(Context.AUDIO_SERVICE);
    }
    
    public void acceptCall() {
        mAudioManager.requestAudioFocus(...);
        mClient.acceptCall(...);
    }
}
```

**改造后**（可测）：
```java
public class CallManager {
    private final IBluetoothClient mClient;
    private final IAudioController mAudioController;
    
    // 构造注入：外部传入依赖，测试时可替换
    public CallManager(IBluetoothClient client, IAudioController audioController) {
        mClient = client;
        mAudioController = audioController;
    }
    
    public void acceptCall() {
        mAudioController.requestCallAudioFocus();
        mClient.acceptCall();
    }
}
```

**测试代码**：
```java
@Test
public void acceptCall_shouldRequestAudioFocusThenAccept() {
    IBluetoothClient mockClient = mock(IBluetoothClient.class);
    IAudioController mockAudio = mock(IAudioController.class);
    CallManager manager = new CallManager(mockClient, mockAudio);
    
    manager.acceptCall();
    
    InOrder inOrder = inOrder(mockAudio, mockClient);
    inOrder.verify(mockAudio).requestCallAudioFocus();
    inOrder.verify(mockClient).acceptCall();
}
```

### 2. Wrapper / Adapter 模式（隔离框架 API）

原则：**永远不让业务代码直接 import android.bluetooth.***

```java
// 定义接口
public interface IBluetoothClient {
    boolean isConnected();
    List<BluetoothCallInfo> getActiveCalls();
    boolean dial(String number);
    boolean acceptCall();
    boolean rejectCall();
    void registerCallback(IBluetoothCallback callback);
}

// 真实实现（生产环境用）
public class BluetoothClientImpl implements IBluetoothClient {
    private final BluetoothHeadsetClient mHeadsetClient;
    
    @Override
    public boolean dial(String number) {
        return mHeadsetClient.dial(mDevice, number) != null;
    }
    // ...
}

// 测试时直接 mock IBluetoothClient，不需要真实蓝牙
```

### 3. 状态机的显式建模与测试

蓝牙电话的本质就是一个**有限状态机**：

```
          dial()         remote accept
IDLE ─────────────→ DIALING ──────────→ ACTIVE
  ↑                                        │
  │        reject()                        │ remote hangup
  │←──── INCOMING ←── incoming event       │
  │          │                             │
  │          │ accept()                    │
  │          └────────→ ACTIVE             │
  │                       │                │
  │    hangup()           │    hold()      │
  └───────────────────────┘ ←──── HELD ←───┘
```

**推荐：把状态机从业务类中独立出来**：
```java
public class CallStateMachine {
    private CallState mCurrentState = CallState.IDLE;
    
    public CallState getCurrentState() { return mCurrentState; }
    
    public boolean canDial() {
        return mCurrentState == CallState.IDLE;
    }
    
    public boolean canAccept() {
        return mCurrentState == CallState.INCOMING;
    }
    
    public void onEvent(CallEvent event) {
        switch (mCurrentState) {
            case IDLE:
                if (event == CallEvent.INCOMING_CALL) mCurrentState = CallState.INCOMING;
                if (event == CallEvent.DIAL_OUT) mCurrentState = CallState.DIALING;
                break;
            case INCOMING:
                if (event == CallEvent.ACCEPT) mCurrentState = CallState.ACTIVE;
                if (event == CallEvent.REJECT) mCurrentState = CallState.IDLE;
                break;
            // ...
        }
    }
}
```

**状态机测试就极其清晰**：
```java
@Test
public void incomingCall_thenAccept_shouldTransitToActive() {
    CallStateMachine sm = new CallStateMachine();
    
    sm.onEvent(CallEvent.INCOMING_CALL);
    assertThat(sm.getCurrentState()).isEqualTo(CallState.INCOMING);
    
    sm.onEvent(CallEvent.ACCEPT);
    assertThat(sm.getCurrentState()).isEqualTo(CallState.ACTIVE);
}

@Test
public void activeCall_cannotAcceptAgain() {
    CallStateMachine sm = new CallStateMachine();
    sm.onEvent(CallEvent.INCOMING_CALL);
    sm.onEvent(CallEvent.ACCEPT);
    
    assertThat(sm.canAccept()).isFalse();
}

@Test
public void incomingCall_thenBluetoothDisconnect_shouldResetToIdle() {
    CallStateMachine sm = new CallStateMachine();
    sm.onEvent(CallEvent.INCOMING_CALL);
    sm.onEvent(CallEvent.BLUETOOTH_DISCONNECTED);
    
    assertThat(sm.getCurrentState()).isEqualTo(CallState.IDLE);
}
```

### 4. 异步逻辑的同步化测试

车机代码大量使用 Handler/Executor/回调，测试中需要"控制时间"：

**方法 A：DirectExecutor（替换线程池）**
```java
// 生产代码
public class ContactLoader {
    private final Executor mExecutor;
    private final IContactRepository mRepo;
    
    public ContactLoader(Executor executor, IContactRepository repo) {
        mExecutor = executor;
        mRepo = repo;
    }
    
    public void loadAsync(Callback callback) {
        mExecutor.execute(() -> {
            List<Contact> contacts = mRepo.queryAll();
            callback.onLoaded(contacts);
        });
    }
}

// 测试代码：用同步 Executor
@Test
public void loadAsync_shouldCallbackWithContacts() {
    Executor directExecutor = Runnable::run; // 同步执行！
    IContactRepository fakeRepo = () -> Arrays.asList(contact1, contact2);
    ContactLoader loader = new ContactLoader(directExecutor, fakeRepo);
    
    List<Contact> result = new ArrayList<>();
    loader.loadAsync(result::addAll);
    
    assertThat(result).hasSize(2);
}
```

**方法 B：ShadowLooper（Robolectric 处理 Handler）**
```java
@Test
public void postDelayedAction_shouldExecuteAfterDelay() {
    manager.scheduleAutoReconnect(5000); // 内部用 Handler.postDelayed
    
    // 时间还没到，不应该执行
    assertThat(manager.isReconnecting()).isFalse();
    
    // 快进时间
    ShadowLooper.idleMainLooper(5000, TimeUnit.MILLISECONDS);
    
    assertThat(manager.isReconnecting()).isTrue();
}
```

**方法 C：FakeClock（替换 SystemClock）**
```java
public interface Clock {
    long elapsedRealtime();
    long currentTimeMillis();
}

public class FakeClock implements Clock {
    private long mTime = 0;
    
    public void advance(long millis) { mTime += millis; }
    
    @Override
    public long elapsedRealtime() { return mTime; }
    
    @Override
    public long currentTimeMillis() { return mTime; }
}
```

---

## 四、从 0 到 80% 的实战路线图

### Phase 1：基础建设（第 1~2 周）

**目标：能跑通第一个测试**

| 任务 | 产出 |
|------|------|
| 配置模块的 `build.gradle` 测试依赖 | JUnit + Mockito + Robolectric + Truth |
| 配置 JaCoCo | 能生成覆盖率报告 |
| 选 1 个纯 Java 工具类编写测试 | 第一个绿色测试 ✓ |
| 学习 Mockito 基本用法 | mock / when / verify 三板斧 |

推荐先测的类：
- `PhoneNumberFormatter`
- `CallLogParser`
- `ContactNameMatcher`
- 任何不依赖 Android API 的工具类

### Phase 2：核心逻辑测试（第 3~4 周）

**目标：覆盖核心业务逻辑，覆盖率 40%~60%**

| 任务 | 产出 |
|------|------|
| 把 CallManager / PhoneManager 中的纯逻辑抽取到独立类 | 可测试的业务类 |
| 为系统 API 建立 Wrapper 接口 | `IBluetoothClient`, `IAudioController` 等 |
| 编写状态机测试 | 通话状态流转全覆盖 |
| 编写业务决策测试 | 多设备选择、自动接听等逻辑 |
| 学习 ArgumentCaptor 和 Answer | 能测试回调场景 |

### Phase 3：补齐边界与异常（第 5~6 周）

**目标：覆盖率突破 80%**

覆盖率从 60% 到 80% 的关键：**测异常路径和边界条件**。

需要补充的测试场景：

```
类别          │  具体场景
─────────────┼────────────────────────────
空值边界      │ null 号码、空联系人列表、空设备名
异常状态      │ 蓝牙未开启时拨号、未连接时接听
并发竞争      │ 正在拨号时来电、正在挂断时断连
重复操作      │ 重复注册回调、重复绑定服务
资源释放      │ Service unbind 后再调用、Cursor 关闭后查询
超时          │ 拨号超时、连接超时、PBAP 下载超时
数据异常      │ 畸形号码、超长联系人名、非法 UTF-8
权限缺失      │ 没有蓝牙权限时的降级处理
框架异常      │ ContentResolver 查询抛 SecurityException
```

### Phase 4：持续维护（长期）

**目标：让测试成为开发流程的一部分**

- 新功能必须同步提交测试
- CI 集成：MR/PR 自动跑测试 + 覆盖率检查
- 覆盖率不允许下降（ratchet 策略）
- 定期 review 测试质量（不只看数字）

---

## 五、常见陷阱与避坑指南

### 陷阱 1：为了覆盖率而覆盖率

```java
// ❌ 这种测试毫无价值 —— 只是在测 Mockito 本身
@Test
public void test_mock_returns_what_i_told_it_to() {
    when(repo.getCount()).thenReturn(5);
    assertThat(repo.getCount()).isEqualTo(5); // 废话测试
}
```

正确做法：测试的是**你的代码在得到这个返回值后做了什么**。

### 陷阱 2：测试和实现强耦合

```java
// ❌ 测试绑定了内部实现顺序和次数
verify(btClient, times(1)).queryPhonebook();
verify(btClient, times(1)).getCallList();
verify(logger, times(3)).log(any());
```

应该**验证行为结果，而不是内部调用细节**。除非调用顺序本身就是业务需求（如：必须先获取音频焦点再接听）。

### 陷阱 3：忽略测试的可维护性

```java
// ❌ 一个测试方法 100 行，setup 50 行
@Test
public void testEverythingInOneMethod() {
    // ... 100 行代码 ...
}

// ✅ 拆分清晰，每个测试只验证一件事
@Test public void incomingCall_shouldShowNotification() { ... }
@Test public void incomingCall_shouldPlayRingtone() { ... }
@Test public void incomingCall_withMuteOn_shouldNotPlayRingtone() { ... }
```

### 陷阱 4：不处理 Android 主线程

```java
// ❌ 测试中忘记处理 Handler 消息
manager.postEvent(EVENT_CALL_ENDED);
assertThat(manager.getState()).isEqualTo(IDLE); // 可能失败！因为消息还在队列里

// ✅ 推进 Looper
manager.postEvent(EVENT_CALL_ENDED);
ShadowLooper.idleMainLooper();
assertThat(manager.getState()).isEqualTo(IDLE);
```

---

## 六、测试目录结构建议

```
module-bluetooth-phone/
├── src/
│   ├── main/java/com/oem/phone/
│   │   ├── CallManager.java
│   │   ├── CallStateMachine.java
│   │   ├── ContactRepository.java
│   │   ├── PhoneNumberFormatter.java
│   │   ├── bluetooth/
│   │   │   ├── IBluetoothClient.java          ← 接口
│   │   │   ├── BluetoothClientImpl.java        ← 真实实现
│   │   │   └── BluetoothCallbackDispatcher.java
│   │   └── audio/
│   │       ├── IAudioController.java           ← 接口
│   │       └── AudioControllerImpl.java        ← 真实实现
│   │
│   └── test/java/com/oem/phone/              ← 单元测试目录
│       ├── CallManagerTest.java
│       ├── CallStateMachineTest.java
│       ├── ContactRepositoryTest.java
│       ├── PhoneNumberFormatterTest.java
│       ├── bluetooth/
│       │   └── BluetoothCallbackDispatcherTest.java
│       ├── audio/
│       │   └── (AudioController 是薄封装，不需单测)
│       └── testutil/                          ← 测试工具
│           ├── FakeClock.java
│           ├── FakeBluetoothClient.java
│           └── DirectExecutor.java
```

---

## 七、Gradle 依赖配置参考

```groovy
dependencies {
    // 测试框架
    testImplementation 'junit:junit:4.13.2'
    testImplementation 'org.mockito:mockito-core:4.11.0'
    testImplementation 'org.mockito:mockito-inline:4.11.0'  // 支持 mock final class
    testImplementation 'com.google.truth:truth:1.1.5'
    
    // Robolectric（JVM 上模拟 Android）
    testImplementation 'org.robolectric:robolectric:4.10.3'
    
    // AndroidX Test
    testImplementation 'androidx.test:core:1.5.0'
    testImplementation 'androidx.test:runner:1.5.2'
    testImplementation 'androidx.test.ext:junit:1.1.5'
}

android {
    testOptions {
        unitTests {
            includeAndroidResources = true  // Robolectric 需要
            returnDefaultValues = true       // 未 mock 的 Android API 返回默认值
        }
    }
}
```

---

## 八、学习资源推荐

### 书籍
- 《Effective Unit Testing》— 测试思维入门
- 《Working Effectively with Legacy Code》— 如何给遗留代码补测试（**强烈推荐，直击车机项目痛点**）
- 《xUnit Test Patterns》— 测试模式大全（工具书，按需查阅）

### 在线资源
- [Mockito 官方文档](https://site.mockito.org/) — 最权威的 API 参考
- [Robolectric 官方文档](http://robolectric.org/) — Shadow 类用法
- [Android Developer - Test](https://developer.android.com/training/testing) — Google 官方测试指南
- [JaCoCo 官方文档](https://www.jacoco.org/jacoco/trunk/doc/) — 覆盖率配置

### 实践建议
- 不要从零开始学理论，直接**拿模块里一个类动手写测试**
- 遇到"这个类没法测"→ 思考"怎么改才能测"→ 这就是学习可测试性设计
- 每天花 30 分钟写测试，比突击一周效果好

---

## 九、总结：从本质到行动的路径

```
你需要解决的根本问题：
    代码和框架耦合太紧 → 测不了 → 覆盖率上不去

解决路径：
    1. 抽接口、注入依赖、分层隔离 → 让代码可测（第1层）
    2. 识别高价值目标、制定策略     → 让测试有效（第2层）
    3. 掌握 JUnit/Mockito/Robolectric → 让测试能写（第3层）
    4. 覆盖边界、异常、异步         → 让覆盖率达标（冲刺80%）

一句话：
    单元测试 80%+ 的关键不是"会写测试"，
    而是"把代码改造成值得测、能够测的样子"。
```

---

> *本文档由 Claude 生成，侧重核心思维模型和实战落地建议。*
> *可与 `向导_verGPT.md` 对照阅读，互为补充。*
> *实战问答部分请见 `Q&A01.md`。*
