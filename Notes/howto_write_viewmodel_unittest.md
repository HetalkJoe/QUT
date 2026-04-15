# 从 0 开始给 BluetoothPhoneViewModel 写单元测试

> 这份文档不给你写好的测试代码，而是告诉你"怎么想、怎么拆、怎么写"，让你自己动手练。

---

## 第一步：搞清楚"测什么"——在脑子里画出被测类的输入输出

在写任何测试之前，先不要看代码细节，而是把 `BluetoothPhoneViewModel` 当成一个**黑盒**，画出它的"入口"和"出口"：

```
         【入口：你能操作它的方式】                    【出口：你能观察到的结果】
         ─────────────────────                    ─────────────────────
         start()                                  getCallState() → LiveData<CallState>
         stop()                                   getConnected() → LiveData<Boolean>
         dial(number)                             getDeviceName() → LiveData<String>
         acceptCall()                             getPhoneNumber() → LiveData<String>
         rejectCall()                             getErrorMessage() → LiveData<String>
         hangupCall()
         holdCall()                               以及：
         resumeCall()                             hfpClient 的方法是否被调用了？
                                                  （用 Mockito.verify 验证）
         【隐藏入口：蓝牙回调】
         ─────────────────────
         start() 时注册的 HfpCallback
           → onCallStateChanged(rawState, number)
           → onConnectionStateChanged(connected, deviceName)
```

**核心认知**：单元测试就是"**我通过入口做了某个操作，然后检查出口的结果是否符合预期**"。没有别的了。

---

## 第二步：搞清楚"需要准备什么"——测试的基础设施

### 2.1 你需要 Mock 掉 IHfpClient

`BluetoothPhoneViewModel` 构造函数需要两个参数：

```java
public BluetoothPhoneViewModel(IHfpClient hfpClient, Executor executor)
```

- **`IHfpClient`**：这是蓝牙底层接口。测试时你不需要真的蓝牙设备，用 Mockito 创建一个假的就行
- **`Executor`**：测试时传入 `Runnable::run`，让回调同步执行（不用处理多线程）

### 2.2 你需要解决 LiveData 在测试中不工作的问题

LiveData 内部依赖 Android 主线程（`Looper.getMainLooper()`），在纯 JVM 测试中没有主线程，直接用会报错。

解决办法：用 `InstantTaskExecutorRule`，它把 LiveData 的后台执行器替换成同步执行。

但这是 JUnit4 的 `@Rule`，JUnit5 里不能直接用。你需要自己写一个等价的东西。

### 2.3 你需要能"捕获"ViewModel 内部注册的 HfpCallback

看这段代码：

```java
// BluetoothPhoneViewModel.java 第 60 行
private final HfpCallback hfpCallback = new HfpCallback() { ... };

// 第 109 行
hfpClient.registerCallback(hfpCallback);
```

`start()` 时会调用 `hfpClient.registerCallback(某个callback)`。你需要在测试中**拿到这个 callback**，然后**手动调用**它来模拟蓝牙事件。

怎么拿？用 Mockito 的 `ArgumentCaptor`：

```java
ArgumentCaptor<HfpCallback> captor = ArgumentCaptor.forClass(HfpCallback.class);
verify(mockHfpClient).registerCallback(captor.capture());
HfpCallback callback = captor.getValue();
// 现在你可以手动触发蓝牙事件了：
callback.onCallStateChanged(RawState.CALL_STATE_INCOMING, "13800138000");
```

这是整个测试中**最关键的一步**——拿到 callback，你才能模拟蓝牙底层的行为。

---

## 第三步：搭建测试骨架——每个测试文件都需要的"脚手架"

在你的空白测试文件中，你需要搭出这样的结构：

```
BluetoothPhoneViewModelTest
├── 字段声明
│   ├── 被测对象：BluetoothPhoneViewModel viewModel
│   ├── Mock 对象：IHfpClient mockHfpClient（Mockito 创建的假对象）
│   └── 捕获器：ArgumentCaptor<HfpCallback>（用来抓 callback）
│
├── @BeforeEach setUp()（每个测试方法执行前都会跑一次）
│   ├── 初始化 Mockito Mock
│   ├── 解决 LiveData 主线程问题
│   ├── 创建 viewModel = new BluetoothPhoneViewModel(mockHfpClient, Runnable::run)
│   └── 调用 viewModel.start()
│
├── @AfterEach tearDown()（每个测试方法执行后都会跑一次）
│   └── 清理 LiveData 主线程 hack
│
├── 辅助方法（减少重复代码）
│   ├── captureCallback()：从 mockHfpClient 上捕获 HfpCallback
│   ├── simulateConnect()：模拟蓝牙连接
│   ├── simulateIncoming(number)：模拟来电
│   └── ...
│
└── 测试方法（@Test）
    ├── 生命周期测试
    ├── 连接状态测试
    ├── 状态转移测试
    ├── 用户操作测试
    └── 异常防护测试
```

### 关键点：解决 LiveData 的主线程问题

JUnit5 没有 `@Rule`，但你可以在 `@BeforeEach` 里手动设置：

```java
import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

@BeforeEach
void setUp() {
    // 把 LiveData 的执行器替换成同步的，这样 setValue 后立刻能 getValue
    ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
        @Override
        public void executeOnDiskIO(Runnable runnable) { runnable.run(); }
        @Override
        public void postToMainThread(Runnable runnable) { runnable.run(); }
        @Override
        public boolean isMainThread() { return true; }
    });
}

@AfterEach
void tearDown() {
    // 还原，避免影响其他测试
    ArchTaskExecutor.getInstance().setDelegate(null);
}
```

这段代码等价于 JUnit4 的 `InstantTaskExecutorRule`，只是换了 JUnit5 的写法。

---

## 第四步：想清楚测试用例——"我到底要验证哪些行为"

不要上来就写代码，先列出你要验证的场景。按**功能分组**思考：

### 第 1 组：初始状态验证

刚创建 ViewModel、还没做任何操作时，LiveData 的值应该是什么？

| 测试场景 | 预期结果 |
|---------|---------|
| 初始 callState | IDLE |
| 初始 connected | false |
| 初始 phoneNumber | "" |

这是最简单的测试，一个 `assertEquals` 就行。**从这里开始写你的第一个测试**。

### 第 2 组：生命周期 start/stop

| 测试场景 | 操作 | 验证什么 |
|---------|------|---------|
| start 注册回调 | 调 start() | verify mockHfpClient.registerCallback 被调用了 |
| start 幂等 | 连调两次 start() | registerCallback 只被调用 1 次 |
| stop 解绑回调 | start() 然后 stop() | verify unregisterCallback 被调用了 |
| stop 重置状态 | 先模拟到 ACTIVE，再 stop() | callState 回到 IDLE |
| stop 幂等 | 连调两次 stop() | unregisterCallback 只被调用 1 次 |

### 第 3 组：蓝牙连接/断开

| 测试场景 | 操作 | 验证什么 |
|---------|------|---------|
| 连接成功 | callback.onConnectionStateChanged(true, "CarBT") | connected=true, deviceName="CarBT" |
| 断开 | callback.onConnectionStateChanged(false, null) | connected=false, deviceName="" |
| 断连强制 IDLE | 先到 ACTIVE 状态，然后触发断连 | callState 变为 IDLE，phoneNumber 清空 |

### 第 4 组：正常状态转移（核心！覆盖率大户）

| 测试场景 | 回调触发 | 预期 callState 变化 |
|---------|---------|-------------------|
| 来电 | onCallStateChanged(INCOMING, "138xxx") | IDLE → INCOMING |
| 来电后接听 | 先 INCOMING，再 onCallStateChanged(ACTIVE, "138xxx") | INCOMING → ACTIVE |
| 来电后拒接 | 先 INCOMING，再 onCallStateChanged(IDLE, null) | INCOMING → IDLE |
| 拨号 | onCallStateChanged(OUTGOING, "139xxx") | IDLE → OUTGOING |
| 拨号后对方接听 | 先 OUTGOING，再 onCallStateChanged(ACTIVE, "139xxx") | OUTGOING → ACTIVE |
| 通话中挂断 | 先 ACTIVE，再 onCallStateChanged(IDLE, null) | ACTIVE → IDLE |
| 通话中保持 | 先 ACTIVE，再 onCallStateChanged(HELD, "138xxx") | ACTIVE → HELD |
| 保持后恢复 | 先 HELD，再 onCallStateChanged(ACTIVE, "138xxx") | HELD → ACTIVE |

### 第 5 组：用户操作方法

| 测试场景 | 前置条件 | 操作 | 验证什么 |
|---------|---------|------|---------|
| dial 成功 | isConnected()=true, 状态 IDLE | dial("138xxx") | verify hfpClient.dial("138xxx") 被调用 |
| dial 未连接 | isConnected()=false | dial("138xxx") | errorMessage 有值，dial 未被调用 |
| dial 空号码 | isConnected()=true | dial("") | errorMessage 有值 |
| dial null 号码 | isConnected()=true | dial(null) | errorMessage 有值 |
| dial 非 IDLE 状态 | isConnected()=true, 状态 ACTIVE | dial("138xxx") | errorMessage 有值 |
| acceptCall 成功 | isConnected()=true, 状态 INCOMING | acceptCall() | verify hfpClient.acceptCall() |
| acceptCall 非 INCOMING | isConnected()=true, 状态 IDLE | acceptCall() | errorMessage 有值 |
| rejectCall/hangupCall/holdCall/resumeCall | 同理... | ... | ... |

### 第 6 组：异常防护

| 测试场景 | 操作 | 验证什么 |
|---------|------|---------|
| 重复事件去重 | 连续发两次 INCOMING | 第二次不改变状态（用 observer 计数或验证 setValue 次数） |
| 非法状态转移 | 在 IDLE 时直接发 ACTIVE | callState 保持 IDLE，errorMessage 有值 |
| stop 后回调忽略 | stop() 后再触发 callback | callState 不变 |

---

## 第五步：写一个测试方法的完整思维过程

以 **"来电后接听"** 为例，展示从思考到代码的全过程：

### 思考过程

```
1. 我要测什么？
   → 收到来电回调后，状态从 IDLE 变成 INCOMING；接听后变成 ACTIVE

2. 前置条件是什么？
   → ViewModel 已 start()（这样 callback 才注册了）
   → 蓝牙已连接（这里不需要，因为是底层直接推的回调，不经过 isConnected 校验）

3. 我怎么触发"来电"事件？
   → 拿到 callback，调用 callback.onCallStateChanged(CALL_STATE_INCOMING, "13800138000")

4. 我怎么触发"接听"事件？
   → 调用 callback.onCallStateChanged(CALL_STATE_ACTIVE, "13800138000")

5. 我怎么验证结果？
   → assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue())
   → assertEquals("13800138000", viewModel.getPhoneNumber().getValue())
```

### 代码结构（伪代码，留给你自己填）

```java
@Test
void 来电后接听_状态变为ACTIVE() {
    // Arrange（准备）
    // ... 拿到 callback
    
    // Act（执行）
    // ... 先触发来电，再触发接听

    // Assert（断言）
    // ... 检查 callState、phoneNumber
}
```

---

## 第六步：写测试的顺序建议（从简单到复杂）

不要一上来就测异常场景，按这个顺序一步一步来：

```
第 1 个测试：初始状态是 IDLE                 ← 最简单，建立信心
第 2 个测试：start() 注册了回调               ← 学会 verify
第 3 个测试：连接成功更新 LiveData             ← 学会 captor + callback
第 4 个测试：来电状态转移 IDLE → INCOMING      ← 学会模拟蓝牙事件
第 5 个测试：来电后接听 → ACTIVE              ← 学会多步操作
第 6 个测试：dial 成功                       ← 学会 when(...).thenReturn(...)
第 7 个测试：dial 未连接 → 错误提示            ← 学会测异常分支
第 8 个测试：stop 后回调忽略                  ← 学会测防护逻辑
...后面就是不断重复上面的模式了
```

---

## 第七步：你会用到的 Mockito 核心操作速查

| 你想做的事 | Mockito 写法 |
|-----------|-------------|
| 创建假对象 | `IHfpClient mock = Mockito.mock(IHfpClient.class)` |
| 让假对象的方法返回指定值 | `when(mock.isConnected()).thenReturn(true)` |
| 验证方法被调用了 | `verify(mock).dial("138xxx")` |
| 验证方法被调用了 N 次 | `verify(mock, times(1)).registerCallback(any())` |
| 验证方法没被调用 | `verify(mock, never()).dial(any())` |
| 捕获方法参数 | `ArgumentCaptor<HfpCallback> c = ArgumentCaptor.forClass(HfpCallback.class); verify(mock).registerCallback(c.capture()); HfpCallback cb = c.getValue();` |

---

## 第八步：辅助方法的设计思路

你会发现很多测试都需要"先让状态到达某个位置"，比如：

- 测挂断 → 需要先到 ACTIVE
- 测保持 → 需要先到 ACTIVE
- 测恢复 → 需要先到 HELD（要先到 ACTIVE 再到 HELD）

每次都写一遍 `callback.onCallStateChanged(...)` 很烦。所以你应该抽出辅助方法：

```java
/** 通过回调模拟：将状态推进到 INCOMING */
private void driveToIncoming(HfpCallback cb, String number) {
    cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, number);
}

/** 通过回调模拟：将状态推进到 ACTIVE（经历 INCOMING → ACTIVE） */
private void driveToActive(HfpCallback cb, String number) {
    driveToIncoming(cb, number);
    cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, number);
}

/** 通过回调模拟：将状态推进到 HELD */
private void driveToHeld(HfpCallback cb, String number) {
    driveToActive(cb, number);
    cb.onCallStateChanged(RawState.CALL_STATE_HELD, number);
}
```

---

## 总结：写单测的万能公式

每一个 `@Test` 方法都是这三步：

```
1. Arrange（准备）：设置好前置条件
   - Mock 的返回值（when...thenReturn）
   - 把状态推到需要的位置（用辅助方法）

2. Act（执行）：做一个动作
   - 调用 viewModel 的方法，或者触发 callback

3. Assert（断言）：检查结果
   - assertEquals 检查 LiveData 的值
   - verify 检查 Mock 的方法是否被调用
```

就这么简单。每个测试只测**一个行为**，保持测试方法短小（通常 5~10 行）。

---

## 附：完整的测试用例清单（供你逐个攻克）

一共约 25~30 个测试，全部写完预计覆盖率 80%+。

```
□ 初始状态 callState 为 IDLE
□ 初始状态 connected 为 false
□ start 注册回调
□ start 幂等（重复调用只注册一次）
□ stop 解绑回调
□ stop 状态重置为 IDLE
□ stop 幂等
□ 蓝牙连接成功
□ 蓝牙断开
□ 蓝牙断连强制回到 IDLE
□ 来电 IDLE→INCOMING
□ 来电后接听 INCOMING→ACTIVE
□ 来电后拒接 INCOMING→IDLE
□ 拨号 IDLE→OUTGOING
□ 拨号后对方接听 OUTGOING→ACTIVE
□ 通话挂断 ACTIVE→IDLE
□ 通话保持 ACTIVE→HELD
□ 保持恢复 HELD→ACTIVE
□ 重复事件去重（连续相同状态忽略）
□ 非法状态转移被拒绝（如 IDLE 直接到 ACTIVE）
□ stop 后回调被忽略
□ dial 成功调用 hfpClient.dial
□ dial 蓝牙未连接 → 错误提示
□ dial 空号码 → 错误提示
□ dial null 号码 → 错误提示
□ dial 非 IDLE 状态 → 错误提示
□ acceptCall 成功
□ acceptCall 非 INCOMING → 错误提示
□ acceptCall 蓝牙未连接 → 错误提示
□ rejectCall / hangupCall / holdCall / resumeCall 同理...
```

现在，打开你的 `BluetoothPhoneViewModelTest.java`，从**第一个测试"初始状态 callState 为 IDLE"**开始写吧。
