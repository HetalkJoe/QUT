# Jetpack（Lifecycle / ViewModel / LiveData）主题：JUnit5 + Mockito 常用接口、注解、流程、思想

> 目标：在 **本地 JVM 单元测试**中，高效测试包含 Jetpack `Lifecycle` / `ViewModel` / `LiveData` 的业务逻辑，做到“快、稳、可维护”。  
> 重点：**JUnit5 的组织方式 + Mockito 的替身策略 + Jetpack 的可测性技巧**（尤其是 LiveData 同步执行）。

---

## 零、先用一句大白话说清楚：你到底在测什么？

把 Jetpack 放到测试里，很多人会被名词吓到。其实可以把它拆成三件事：

- **Lifecycle**：一个“开关”，告诉你“现在 UI 是否处于可见/可交互阶段”
- **ViewModel**：一个“脑子”，负责根据输入做决策、输出状态
- **LiveData**：一个“广播喇叭”，把状态变化通知给 UI

所以你在单元测试里，本质是在验证：

> 当输入/事件发生时，**ViewModel 的决策是否正确**，并且通过 LiveData **发出了正确的状态**（以及调用了正确的依赖）。

---

## 一、你要先搞清楚的核心思想（比 API 更重要）

- **思想 1：把 Android 依赖隔离到边缘**
  - `ViewModel` 里尽量只保留“状态与决策”，不要直接 new `Repository`、不要直接调用 Framework 静态方法。
  - 通过构造注入（或工厂）把依赖传进来，让 Mockito 可以替换。

- **思想 2：LiveData 测试的本质是“控制时序”**
  - LiveData 默认可能依赖主线程/ArchTaskExecutor 的调度。
  - 单测要让它**同步执行**：要么用 `InstantTaskExecutorRule`（传统做法），要么用 **JUnit5 Extension** 实现同样效果。

- **思想 3：不要测试 Jetpack 本身，测试你的业务行为**
  - 你不需要证明 LiveData 会通知 Observer（那是库的职责）。
  - 你需要验证：在某个输入/事件下，你的 ViewModel 是否发出了正确的状态、调用了正确的依赖、处理了异常分支。

---

## 二、常见类/接口速查（你会在测试里频繁用到）

### 1) Lifecycle 相关

- **`LifecycleOwner`**：生命周期拥有者（Activity/Fragment 的抽象）
- **`Lifecycle`**：生命周期状态机的抽象
- **`LifecycleRegistry`**：一个可手动推进状态的生命周期实现（测试很好用）

典型测试用途：
- 模拟 `ON_START`/`ON_STOP` 等事件
- 验证 ViewModel/Observer 在某些生命周期阶段是否注册/取消订阅

### 2) ViewModel 相关

- **`ViewModel`**：保存 UI 状态/业务状态
- **`ViewModelProvider.Factory`**：创建 ViewModel 的工厂（当 ViewModel 需要依赖注入时必用）
- **`SavedStateHandle`**：保存/恢复状态（可以在测试中直接 new 并塞入初值）

### 3) LiveData 相关

- **`LiveData<T>` / `MutableLiveData<T>`**：只读 vs 可写
- **`MediatorLiveData<T>`**：合并多个源
- **`Transformations.map/switchMap`**（或 Kotlin `liveData{}` / Flow）用于派生数据
- **`Observer<T>`**：订阅者

典型测试用途：
- 验证某事件导致的 `LiveData` 值变化序列
- 验证异常分支时的错误状态输出

---

## 三、JUnit5 常用注解/机制（Jupiter）

### 1) 生命周期注解

- **`@Test`**：测试方法
- **`@BeforeEach` / `@AfterEach`**：每个测试前/后
- **`@BeforeAll` / `@AfterAll`**：所有测试前/后（默认需 `static`，可用 `@TestInstance(PER_CLASS)` 取消 static）

### 2) 结构化组织

- **`@Nested`**：按场景分组（IncomingCall、Disconnected、PermissionDenied 等）
- **`@DisplayName`**：让用例名字像“需求描述”
- **`@Tag`**：标记测试（例如 `fast`、`flaky`、`integration`）
- **`@Disabled`**：临时禁用（建议写清原因）

### 3) 参数化测试（非常适合状态机/映射逻辑）

- **`@ParameterizedTest`**
- **`@ValueSource` / `@CsvSource` / `@MethodSource`**

示例（状态映射一类的逻辑非常适合参数化）：

```java
@ParameterizedTest
@CsvSource({
    "0,IDLE",
    "1,INCOMING",
    "2,ACTIVE"
})
void mapCallState_shouldReturnExpected(int raw, CallState expected) {
    assertEquals(expected, CallStateMapper.map(raw));
}
```

### 4) 常用断言

- **`Assertions.assertEquals / assertTrue / assertFalse / assertNull / assertNotNull`**
- **`Assertions.assertThrows`**：断言异常
- **`Assertions.assertAll`**：一次性断言多项（失败信息更集中）

---

## 四、Mockito 在 Jetpack 场景的常用注解/接口/写法

### 1) JUnit5 集成 Mockito（核心入口）

- **`@ExtendWith(MockitoExtension.class)`**：JUnit5 方式启用 Mockito

### 2) 常用注解

- **`@Mock`**：创建 mock 依赖
- **`@Spy`**：部分真实、部分替换（慎用，容易写出脆弱测试）
- **`@InjectMocks`**：把 `@Mock` 的依赖注入到被测类（适用于构造注入/字段注入）
- **`@Captor`**：捕获参数（LiveData Observer、callback 等）

### 3) 常用 API（你会反复用）

- **构造替身**
  - `mock(Foo.class)` / `spy(realFoo)`
- **打桩（stub）**
  - `when(repo.load()).thenReturn(data)`
  - `when(repo.load()).thenThrow(new RuntimeException())`
  - `doReturn(x).when(spy).method()`（spy 场景更安全）
- **验证交互（verify）**
  - `verify(repo).save(eq(item))`
  - `verify(repo, never()).delete(any())`
  - `verify(repo, times(2)).load()`
  - `verifyNoMoreInteractions(repo)`
- **捕获参数**
  - `ArgumentCaptor<T>`（例如捕获 `Observer<T>` 或回调接口）
- **顺序验证**
  - `InOrder inOrder = inOrder(a, b); inOrder.verify(a)...; inOrder.verify(b)...;`

---

## 五、Jetpack（LiveData / ViewModel）单测的推荐流程（可复用模板）

### Step 0：确定测试类型

- **纯 JVM 单元测试（最推荐冲覆盖率）**：测 ViewModel、状态机、映射、决策逻辑
- **需要 Android Framework 才能跑的**：再考虑 Robolectric/仪器化（不在本文重点）

### Step 1：搭建 JUnit5 + Mockito 测试骨架

```java
@ExtendWith(MockitoExtension.class)
class MyViewModelTest {

    @Mock MyRepository repo;
    @Mock Logger logger;

    MyViewModel vm;

    @BeforeEach
    void setUp() {
        vm = new MyViewModel(repo, logger);
    }

    @Test
    void load_shouldEmitLoadingThenSuccess() {
        // given
        when(repo.load()).thenReturn(List.of("A"));

        // when
        vm.load();

        // then
        // 断言 vm 的状态变化（见后文 LiveData 同步执行技巧）
    }
}
```

### Step 2：让 LiveData 在测试中同步执行（关键点）

#### 方案 A（传统、稳定）：InstantTaskExecutorRule（JUnit4 Rule）

很多 Android 项目仍然用 JUnit4 跑本地单测时，直接：
- `InstantTaskExecutorRule` + `@Rule`

但你现在是 **JUnit5**。Rule 不是原生机制，需要换成 Extension。

#### 方案 B（推荐）：写一个 JUnit5 Extension 替代 InstantTaskExecutorRule

核心思路：在 `beforeEach` 把 ArchTaskExecutor 设为同步执行器，在 `afterEach` 恢复。

说明：AndroidX `arch-core` 的 `ArchTaskExecutor` 支持设置 delegate。我们在测试开始时把 delegate 换成“同步执行器”，测试结束后还原。

```java
import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public class InstantTaskExecutorExtension
        implements BeforeEachCallback, AfterEachCallback {

    private final TaskExecutor synchronousExecutor = new TaskExecutor() {
        @Override
        public void executeOnDiskIO(Runnable runnable) {
            runnable.run();
        }

        @Override
        public void postToMainThread(Runnable runnable) {
            runnable.run();
        }

        @Override
        public boolean isMainThread() {
            return true;
        }
    };

    @Override
    public void beforeEach(ExtensionContext context) {
        ArchTaskExecutor.getInstance().setDelegate(synchronousExecutor);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }
}
```

使用：

```java
@ExtendWith({MockitoExtension.class, InstantTaskExecutorExtension.class})
class MyViewModelTest { ... }
```

### Step 3：断言 LiveData 输出（两种常用方式）

#### 方式 1：用 `observeForever` + mock 的 Observer

```java
@Test
void load_shouldNotifyObserver() {
    Observer<UiState> observer = mock(Observer.class);
    vm.uiState().observeForever(observer);

    when(repo.load()).thenReturn(List.of("A"));
    vm.load();

    // 验证 Observer 收到过某些状态（序列可用 InOrder）
    verify(observer, atLeastOnce()).onChanged(any());
}
```

适合：你更关注“是否发出了某类事件”或“是否触发了回调”。

#### 方式 2：用测试工具函数 `getOrAwaitValue` 拉取 LiveData 值

常见做法是写一个测试工具方法：订阅一次，等待值出现后返回，避免自己写 CountDownLatch。

这是 Android 单测里的经典工具函数。它解决两个痛点：

- 你不想写 `CountDownLatch` 一堆模板代码
- 你希望断言“最终值”或“第 N 次变化的值”

你可以把它放到 `src/test/java/.../testutil/LiveDataTestUtil.java`。

**可复制实现（简化版）**：

```java
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

public final class LiveDataTestUtil {
    private LiveDataTestUtil() {}

    public static <T> T getOrAwaitValue(LiveData<T> liveData, long timeoutMs)
            throws TimeoutException, InterruptedException {

        AtomicReference<T> data = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);

        Observer<T> observer = new Observer<T>() {
            @Override
            public void onChanged(T value) {
                data.set(value);
                latch.countDown();
                liveData.removeObserver(this);
            }
        };

        liveData.observeForever(observer);

        if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            liveData.removeObserver(observer);
            throw new TimeoutException("LiveData value was never set within " + timeoutMs + "ms");
        }

        return data.get();
    }
}
```

使用示例：

```java
@Test
void load_success_shouldEmitSuccessState() throws Exception {
    when(repo.load()).thenReturn(List.of("A"));
    vm.load();
    UiState state = LiveDataTestUtil.getOrAwaitValue(vm.uiState(), 500);
    assertEquals(UiState.success(List.of("A")), state);
}
```

### Step 4：用参数化测试覆盖状态机/映射/边界

Lifecycle/LiveData 场景常见的“高覆盖率增长点”：
- null/空数据
- 异常（repo 抛异常）
- 重复触发（重复 load）
- 并发/时序（先取消再 load、先 stop 再 emit）

---

## 六、Lifecycle 的测试套路（LifecycleRegistry）

当你的业务逻辑依赖生命周期（例如只在 STARTED 时订阅），可以用 `LifecycleRegistry`：

```java
class TestOwner implements LifecycleOwner {
    private final LifecycleRegistry registry = new LifecycleRegistry(this);
    @Override public Lifecycle getLifecycle() { return registry; }
    void handleEvent(Lifecycle.Event event) { registry.handleLifecycleEvent(event); }
}

@Test
void shouldSubscribeOnlyWhenStarted() {
    TestOwner owner = new TestOwner();
    owner.handleEvent(Lifecycle.Event.ON_CREATE);

    // ... 断言未订阅/未触发 ...

    owner.handleEvent(Lifecycle.Event.ON_START);
    // ... 断言已订阅/开始接收 ...
}
```

---

## 七、常见坑（很影响稳定性）

- **坑 1：LiveData 不同步**  
  - 表现：测试偶现失败、断言取不到值  
  - 解决：InstantTaskExecutor（Rule/Extension）或确保在主线程执行/同步调度

- **坑 2：过度 verify 内部细节导致测试脆弱**  
  - 表现：重构 ViewModel 内部实现，测试大量失败  
  - 解决：优先断言 **输出状态**（UiState）与关键交互（保存、上报），少验证日志/辅助调用次数

- **坑 3：spy 滥用**  
  - spy 会让测试和内部实现绑得太死，能不用尽量不用；需要部分替换时用 `doReturn().when(spy)...`

---

## 八、一句话总结

要用 JUnit5 + Mockito 把 Jetpack（Lifecycle / ViewModel / LiveData）测好：  
**靠的是“可测试架构 + 同步化 LiveData + 用状态断言替代内部细节断言”。**

---

## 九、最贴近实际的 6 类用例（你可以直接照着补覆盖率）

下面是 Jetpack 场景里最常见、也最“值钱”的用例类型。每一类都能带来大量分支覆盖率。

### 1) 成功路径：Loading → Success（状态序列）

你想要的断言通常不是“最后是 Success”这么简单，而是要保证**状态顺序**对 UI 是友好的：

```java
@Test
void load_shouldEmitLoadingThenSuccess_inOrder() {
    Observer<UiState> observer = mock(Observer.class);
    vm.uiState().observeForever(observer);
    when(repo.load()).thenReturn(List.of("A"));

    vm.load();

    InOrder inOrder = inOrder(observer);
    inOrder.verify(observer).onChanged(UiState.loading());
    inOrder.verify(observer).onChanged(UiState.success(List.of("A")));
}
```

### 2) 失败路径：Loading → Error（异常）

典型要点：
- Error 是否包含错误码/错误文案（不要只 assertNotNull）
- 是否触发关键副作用（上报、记录日志、降级）

```java
@Test
void load_whenRepoThrows_shouldEmitError() {
    Observer<UiState> observer = mock(Observer.class);
    vm.uiState().observeForever(observer);
    when(repo.load()).thenThrow(new RuntimeException("net down"));

    vm.load();

    verify(observer).onChanged(UiState.loading());
    verify(observer).onChanged(argThat(state -> state.isError()));
    verify(logger).e(contains("net down"));
}
```

### 3) 空数据分支：Success(empty) vs EmptyState

很多项目会把“空列表”当成独立分支（这是覆盖率常见缺口）：

```java
@Test
void load_whenEmpty_shouldEmitEmptyState() {
    when(repo.load()).thenReturn(List.of());
    vm.load();
    UiState state = LiveDataTestUtil.getOrAwaitValue(vm.uiState(), 500);
    assertEquals(UiState.empty(), state);
}
```

### 4) 幂等/去重：重复触发不重复请求

真实场景：
- 用户连续点击刷新按钮
- 界面反复 onResume 导致重复 load

```java
@Test
void load_calledTwice_shouldRequestOnce_ifInFlight() {
    when(repo.load()).thenReturn(List.of("A"));
    vm.load();
    vm.load();
    verify(repo, times(1)).load();
}
```

> 如果你的业务确实允许重复请求，那就反过来断言 `times(2)`；关键是**用例要体现真实需求**。

### 5) SavedStateHandle：初始化参数为空的错误分支

真实场景：详情页 ViewModel 依赖 `itemId`，itemId 缺失必须进入错误页。

```java
@Test
void init_whenItemIdMissing_shouldEmitError() throws Exception {
    SavedStateHandle handle = new SavedStateHandle(); // 没放 itemId
    MyDetailViewModel vm = new MyDetailViewModel(handle, repo, logger);
    UiState state = LiveDataTestUtil.getOrAwaitValue(vm.uiState(), 500);
    assertTrue(state.isError());
}
```

### 6) 生命周期：STOP 后不再触发副作用（防泄漏）

真实场景：只在 `STARTED` 时订阅/刷新；STOP 后取消订阅避免重复回调。

> 这类测试通常要配合 `LifecycleRegistry`（你前面已经有模板），关键是断言“STOP 后不再调用 repo / 不再发状态”。

