# Mockito 核心方法详解：verify()、never()、eq()

> 目标：深入理解 Mockito 中最常用的三个验证方法在实际单元测试中的应用场景、最佳实践和常见坑。

---

## 目录

1. [verify() - 方法调用验证](#一-verify---方法调用验证)
2. [never() - 验证从未调用](#二-never---验证从未调用)
3. [eq() - 参数精确匹配](#三-eq---参数精确匹配)
4. [组合使用场景](#四-组合使用场景)
5. [常见陷阱与最佳实践](#五-常见陷阱与最佳实践)

---

## 一、verify() - 方法调用验证

### 1.1 基本概念

`verify(mock)` 是 Mockito 最核心的验证方法，用于**验证某个 mock 对象的方法是否被调用**，以及调用的次数、参数顺序等。

**核心思想**：单元测试的关键不是验证"代码运行了"，而是验证"发生了正确的交互"。

### 1.2 基本用法

#### 验证至少调用一次

```java
@Test
void testVerifyBasic() {
    List<String> mockList = mock(List.class);
    
    mockList.add("hello");
    mockList.clear();
    
    // 验证 add() 被调用过（至少一次）
    verify(mockList).add("hello");
    
    // 验证 clear() 被调用过（至少一次）
    verify(mockList).clear();
}
```

#### 验证调用次数

```java
@Test
void testVerifyTimes() {
    List<String> mockList = mock(List.class);
    
    mockList.add("one");
    mockList.add("two");
    mockList.add("two");
    
    verify(mockList).add("one");           // 默认 times(1)
    verify(mockList, times(1)).add("one"); // 等价于上面
    verify(mockList, times(2)).add("two"); // 调用了 2 次
    
    // 验证从未调用
    verify(mockList, never()).add("three");
}
```

#### 验证至少/至多调用次数

```java
@Test
void testVerifyAtLeastAtMost() {
    List<String> mockList = mock(List.class);
    
    mockList.add("item");
    mockList.add("item");
    mockList.add("item");
    
    verify(mockList, atLeast(2)).add("item");   // 至少调用 2 次 ✓
    verify(mockList, atLeastOnce()).add("item"); // 至少调用 1 次 ✓
    verify(mockList, atMost(5)).add("item");     // 最多调用 5 次 ✓
    verify(mockList, atMost(3)).add("item");     // 最多调用 3 次 ✓
    
    // atMost(2) 会失败，因为实际调用了 3 次
    // verify(mockList, atMost(2)).add("item");
}
```

#### 验证调用顺序

```java
@Test
void testVerifyInOrder() {
    List<String> firstList = mock(List.class);
    List<String> secondList = mock(List.class);
    
    firstList.add("first");
    secondList.add("second");
    firstList.add("third");
    
    InOrder inOrder = inOrder(firstList, secondList);
    
    inOrder.verify(firstList).add("first");
    inOrder.verify(secondList).add("second");
    inOrder.verify(firstList).add("third");
}
```

### 1.3 高级用法

#### 验证超时（异步场景）

```java
@Test
void testVerifyTimeout() throws InterruptedException {
    ExecutorService executor = Executors.newSingleThreadExecutor();
    List<String> mockList = mock(List.class);
    
    executor.submit(() -> {
        try {
            Thread.sleep(100);
            mockList.add("async-item");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    });
    
    // 等待最多 1 秒，直到被调用
    verify(mockList, timeout(1000)).add("async-item");
    
    // 等待最多 1 秒，且只调用 1 次
    verify(mockList, timeout(1000).times(1)).add("async-item");
    
    executor.shutdown();
}
```

#### 验证无其他调用

```java
@Test
void testVerifyNoMoreInteractions() {
    List<String> mockList = mock(List.class);
    
    mockList.add("one");
    mockList.size();
    
    verify(mockList).add("one");
    verify(mockList).size();
    
    // 在上面两个调用之后，不能再有其他调用
    verifyNoMoreInteractions(mockList); // 通过
    
    // 如果有其他未验证的调用，会失败
    // mockList.clear();
    // verifyNoMoreInteractions(mockList); // 抛出异常
}
```

#### 验证某个 mock 完全未被调用

```java
@Test
void testVerifyNoInteractions() {
    List<String> mockList = mock(List.class);
    List<String> anotherMock = mock(List.class);
    
    mockList.add("used");
    anotherMock.add("also used");
    
    verify(mockList).add("used");
    
    // anotherMock 有调用，但未被 verify，这不是 verifyNoInteractions
    // verifyNoInteractions(check for zero interactions entirely)
    
    List<String> unusedMock = mock(List.class);
    verifyNoInteractions(unusedMock); // 通过
    
    // verifyNoInteractions(mockList); // 抛出异常，因为被调用过
}
```

---

## 二、never() - 验证从未调用

### 2.1 基本概念

`never()` 是 `Mockito.times(0)` 的简称，用于**验证某个方法从未被调用**。

**核心场景**：
- 验证错误路径不执行某些操作
- 验证防御性编程中的"不作为"
- 确保副作用不会发生

### 2.2 基本用法

#### 验证方法从未调用

```java
@Test
void testNeverBasic() {
    List<String> mockList = mock(List.class);
    
    mockList.add("one");
    
    verify(mockList).add("one");
    verify(mockList, never()).add("two");    // 通过：从未调用 add("two")
    verify(mockList, never()).clear();      // 通过：从未调用 clear()
}
```

### 2.3 实战场景

#### 场景 1：验证异常情况下不执行操作

```java
class PaymentService {
    private EmailService emailService;
    private PaymentGateway paymentGateway;

    public boolean processPayment(Order order) {
        if (order == null || order.getAmount() <= 0) {
            return false; // 无效订单，不应发送邮件或扣款
        }
        
        boolean success = paymentGateway.charge(order.getAmount());
        if (success) {
            emailService.sendConfirmation(order);
        }
        return success;
    }
}

@Test
void testInvalidOrder_shouldNotChargeOrSendEmail() {
    PaymentGateway gateway = mock(PaymentGateway.class);
    EmailService email = mock(EmailService.class);
    PaymentService service = new PaymentService(gateway, email);
    
    // 无效订单
    boolean result = service.processPayment(null);
    
    assertFalse(result);
    verify(gateway, never()).charge(anyDouble());  // 不应扣款
    verify(email, never()).sendConfirmation(any()); // 不应发邮件
}
```

#### 场景 2：验证条件分支的"不执行"

```java
class AudioController {
    private AudioManager audioManager;
    private CallStateManager stateManager;

    public void requestAudioFocusIfNeeded() {
        if (stateManager.isInActiveCall()) {
            audioManager.requestFocus();
        }
        // 非通话状态，不请求焦点
    }
}

@Test
void testRequestAudioFocus_whenNotInCall_shouldNotRequest() {
    AudioManager audio = mock(AudioManager.class);
    CallStateManager state = mock(CallStateManager.class);
    AudioController controller = new AudioController(audio, state);
    
    when(state.isInActiveCall()).thenReturn(false);
    
    controller.requestAudioFocusIfNeeded();
    
    verify(audio, never()).requestFocus(); // 不应请求焦点
}
```

#### 场景 3：验证幂等性（重复调用安全）

```java
class ResourceManager {
    private boolean initialized = false;
    private Database db;

    public void initialize() {
        if (!initialized) {
            db.connect();
            initialized = true;
        }
        // 二次调用，不应重复连接
    }
}

@Test
void testInitialize_idempotent_shouldNotConnectTwice() {
    Database db = mock(Database.class);
    ResourceManager manager = new ResourceManager(db);
    
    manager.initialize();
    manager.initialize();
    manager.initialize();
    
    // 无论初始化多少次，只应连接一次
    verify(db, times(1)).connect();
}
```

### 2.4 never() 的等价写法

```java
// 这四种写法完全等价
verify(mock, never()).method();
verify(mock, times(0)).method();
verify(mock, atMost(0)).method();
verify(mock, after(0).times(0)).method(); // 超时 0ms，调用 0 次
```

---

## 三、eq() - 参数精确匹配

### 3.1 基本概念

`eq()` 用于**精确匹配方法参数**，告诉 Mockito 使用 `equals()` 方法来比较参数值。

**为什么需要 `eq()`？**
- Mockito 默认：基本类型用 `==`，对象用 `equals()`
- 混合匹配器时，**所有参数都必须用匹配器**
- `eq()` 是最常用的匹配器，表示"精确等于"

### 3.2 基本用法

#### 精确匹配字符串

```java
@Test
void testEqString() {
    List<String> mockList = mock(List.class);
    
    mockList.add("hello");
    
    // 下面三种写法等价
    verify(mockList).add("hello");        // 直接传值，Mockito 内部自动转为 eq("hello")
    verify(mockList).add(eq("hello"));    // 显式使用 eq()
    verify(mockList).add(argThat(s -> s.equals("hello"))); // 使用自定义匹配器
}
```

#### 混合多个参数

```java
interface UserService {
    void updateUser(long id, String name, int age);
}

@Test
void testEqMixedParams() {
    UserService service = mock(UserService.class);
    
    service.updateUser(1, "Alice", 25);
    
    // ✅ 正确：所有参数都用匹配器
    verify(service).updateUser(eq(1L), eq("Alice"), eq(25));
    
    // ✅ 正确：基本类型直接写值（自动转为 eq()）
    verify(service).updateUser(1, "Alice", 25);
    
    // ❌ 错误：混合了匹配器和原始值
    // verify(service).updateUser(eq(1), "Alice", anyInt());
    // 报错：Invalid use of argument matchers!
}
```

### 3.3 何时必须显式使用 eq()

#### 场景 1：自定义对象匹配

```java
class User {
    private Long id;
    private String name;
    
    // 构造器、getter、equals、hashCode 省略
}

interface UserRepository {
    User save(User user);
}

@Test
void testEqCustomObject() {
    UserRepository repo = mock(UserRepository.class);
    User user = new User(1L, "Alice");
    
    repo.save(user);
    
    // ✅ 显式使用 eq()，确保 equals() 被正确调用
    verify(repo).save(eq(user));
    
    // ✅ 也可以用 argThat 自定义匹配规则
    verify(repo).save(argThat(u -> u.getId().equals(1L)));
}
```

#### 场景 2：验证包含 null 的参数

```java
interface Dao {
    void query(String sql, Object[] params);
}

@Test
void testEqWithNull() {
    Dao dao = mock(Dao.class);
    
    dao.query("SELECT * FROM users WHERE id = ?", new Object[]{123});
    
    // ✅ eq() 可以处理 null
    verify(dao).query(eq("SELECT * FROM users WHERE id = ?"), eq(new Object[]{123}));
    
    // ❌ 直接传数组可能无法正确匹配
    // verify(dao).query("SELECT * FROM users WHERE id = ?", new Object[]{123});
}
```

### 3.4 eq() 与其他匹配器的配合

```java
@Test
void testEqWithOtherMatchers() {
    Map<String, String> mockMap = mock(Map.class);
    
    mockMap.put("key1", "value1");
    mockMap.put("key2", "value2");
    
    // ✅ eq() 与 anyString() 配合
    verify(mockMap).put(eq("key1"), anyString());
    
    // ✅ eq() 与 argThat 配合
    verify(mockMap).put(argThat(k -> k.startsWith("key")), eq("value2"));
    
    // ✅ eq() 与 isNull() 配合
    mockMap.put(null, "null-key-value");
    verify(mockMap).put(isNull(), eq("null-key-value"));
}
```

---

## 四、组合使用场景

### 4.1 verify() + never() + eq() 的经典三连

```java
@Test
void testCombinedUsage() {
    EmailService emailService = mock(EmailService.class);
    PaymentGateway paymentGateway = mock(PaymentGateway.class);
    OrderService orderService = new OrderService(emailService, paymentGateway);
    
    // 场景：用户提交订单，但余额不足
    Order insufficientOrder = new Order("user123", 1000.0);
    when(paymentGateway.checkBalance("user123")).thenReturn(500.0); // 余额不足
    
    orderService.processOrder(insufficientOrder);
    
    // 1️⃣ verify() + eq()：验证检查余额时传入了正确的用户ID
    verify(paymentGateway).checkBalance(eq("user123"));
    
    // 2️⃣ verify() + never() + eq()：验证未扣款
    verify(paymentGateway, never()).charge(anyDouble());
    
    // 3️⃣ verify() + never()：验证未发送确认邮件
    verify(emailService, never()).sendConfirmation(any(Order.class));
    
    // 4️⃣ verify() + times()
    verify(paymentGateway, times(1)).checkBalance("user123");
}
```

### 4.2 InOrder + never()：验证"必须先A再B"

```java
@Test
void testInOrderWithNever() {
    AudioController audio = mock(AudioController.class);
    BluetoothManager bluetooth = mock(BluetoothManager.class);
    CallManager manager = new CallManager(audio, bluetooth);
    
    manager.handleIncomingCall("13800138000");
    
    InOrder inOrder = inOrder(audio, bluetooth);
    
    // ✅ 先连接蓝牙，再请求音频焦点
    inOrder.verify(bluetooth).connectDevice();
    inOrder.verify(audio).requestFocus();
    
    // ✅ 验证某些操作从未发生
    verify(audio, never()).abandonFocus();
}
```

### 4.3 验证回调场景（ArgumentCaptor + verify + eq）

```java
@Test
void testCallbackWithVerifyEq() {
    BluetoothManager bluetooth = mock(BluetoothManager.class);
    CallManager manager = new CallManager(bluetooth);
    
    manager.start();
    
    // 1️⃣ 捕获回调
    ArgumentCaptor<BluetoothCallback> callbackCaptor = 
        ArgumentCaptor.forClass(BluetoothCallback.class);
    verify(bluetooth).registerCallback(callbackCaptor.capture());
    BluetoothCallback callback = callbackCaptor.getValue();
    
    // 2️⃣ 手动触发回调事件
    callback.onDeviceConnected("DeviceA");
    
    // 3️⃣ 验证内部逻辑
    assertEquals(CallState.CONNECTED, manager.getState());
    verify(bluetooth).registerCallback(eq(callback)); // 验证传入的是同一个回调
}
```

---

## 五、常见陷阱与最佳实践

### 5.1 常见陷阱

#### 陷阱 1：verify() 的 stub 混淆

```java
@Test
void testWrongWay_verifyInStub() {
    List<String> mockList = mock(List.class);
    
    // ❌ 错误：在 stub 中使用 verify
    // when(mockList.add("hello")).thenReturn(true);
    // verify(mockList).add("hello"); // 此时还没调用
    
    // ✅ 正确：先调用，再 verify
    mockList.add("hello");
    verify(mockList).add("hello");
}
```

#### 陷阱 2：eq() 与 any() 混用

```java
@Test
void testTrap_eqAndAnyMixed() {
    Service service = mock(Service.class);
    
    service.method("param1", "param2");
    
    // ❌ 错误：混合了原始值和匹配器
    // verify(service).method(eq("param1"), "param2");
    
    // ✅ 正确：所有参数都用匹配器
    verify(service).method(eq("param1"), eq("param2"));
    
    // ✅ 正确：所有参数都是原始值
    verify(service).method("param1", "param2");
}
```

#### 陷阱 3：never() 的误解

```java
@Test
void testTrap_neverMisunderstanding() {
    List<String> mockList = mock(List.class);
    
    mockList.add("a");
    mockList.add("b");
    
    // ❌ 错误理解：never() 不是"不包含"，而是"从未调用此方法+参数"
    verify(mockList, never()).add("c");     // ✅ 正确：从未调用 add("c")
    // verify(mockList, never()).add("a");  // ❌ 错误：实际调用了 add("a")
}
```

#### 陷阱 4：verify() 后不应再调用 mock

```java
@Test
void testTrap_verifyThenCall() {
    List<String> mockList = mock(List.class);
    
    mockList.add("a");
    verify(mockList).add("a");
    
    // ❌ 错误：verify() 后不应再调用原始方法
    // mockList.add("b"); // verifyNoMoreInteractions() 会失败
    
    verifyNoMoreInteractions(mockList); // 通过
}
```

### 5.2 最佳实践

#### 实践 1：测试命名应体现验证意图

```java
// ❌ 不好的命名
@Test
void testRegister() { }

// ✅ 好的命名：体现"验证什么"
@Test
void register_shouldCallBluetoothConnectOnce() {
    BluetoothManager bluetooth = mock(BluetoothManager.class);
    Manager manager = new Manager(bluetooth);
    
    manager.register();
    
    verify(bluetooth, times(1)).connect();
}

@Test
void register_withInvalidId_shouldNeverCallBluetoothConnect() {
    BluetoothManager bluetooth = mock(BluetoothManager.class);
    Manager manager = new Manager(bluetooth);
    
    manager.register(-1);
    
    verify(bluetooth, never()).connect();
}
```

#### 实践 2：优先验证"外部交互"，而非内部状态

```java
// ❌ 过度依赖内部状态
@Test
void testInternalState() {
    Manager manager = new Manager(bluetooth);
    manager.processOrder(order);
    assertEquals("PROCESSING", manager.getState()); // 脆弱：实现细节
}

// ✅ 验证外部交互
@Test
void testExternalInteraction() {
    EmailService email = mock(EmailService.class);
    OrderService service = new OrderService(email);
    service.processOrder(order);
    verify(email).sendConfirmation(eq(order)); // 稳健：行为契约
}
```

#### 实践 3：使用 @Captor 捕获回调，再用 verify 验证

```java
@ExtendWith(MockitoExtension.class)
class BluetoothManagerTest {
    @Mock BluetoothService bluetooth;
    @Mock AudioController audio;
    @Captor ArgumentCaptor<BluetoothCallback> callbackCaptor;
    
    private CallManager manager;
    
    @BeforeEach
    void setUp() {
        manager = new CallManager(bluetooth, audio);
    }
    
    @Test
    void onDeviceConnected_shouldRequestAudioFocus() {
        manager.start();
        
        // 1. 捕获回调
        verify(bluetooth).registerCallback(callbackCaptor.capture());
        BluetoothCallback callback = callbackCaptor.getValue();
        
        // 2. 触发事件
        callback.onDeviceConnected("DeviceA");
        
        // 3. 验证行为
        verify(audio).requestFocus();
        verify(audio, never()).abandonFocus();
    }
}
```

#### 实践 4：异步场景用 timeout() + verify()

```java
@Test
void testAsyncWithTimeout() {
    AsyncService service = mock(AsyncService.class);
    
    CompletableFuture.runAsync(() -> {
        try {
            Thread.sleep(100);
            service.doAsyncWork(eq("task123"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    });
    
    // ✅ 等待最多 1 秒，直到调用发生
    verify(service, timeout(1000)).doAsyncWork(eq("task123"));
}
```

#### 实践 5：使用 BDD 风格（Given-When-Then）

```java
@Test
void charge_whenBalanceInsufficient_shouldReturnFalse() {
    // Given
    PaymentGateway gateway = mock(PaymentGateway.class);
    when(gateway.checkBalance(eq("user1"))).thenReturn(100.0);
    
    // When
    boolean result = new PaymentService(gateway).charge("user1", 200.0);
    
    // Then
    assertFalse(result);
    verify(gateway).checkBalance(eq("user1"));
    verify(gateway, never()).processPayment(anyDouble());
}
```

---

## 六、速查表

| 方法 | 用途 | 示例 |
|------|------|------|
| `verify(mock)` | 验证至少调用一次 | `verify(list).add("item")` |
| `verify(mock, times(n))` | 验证精确调用 n 次 | `verify(list, times(2)).add("item")` |
| `verify(mock, never())` | 验证从未调用 | `verify(list, never()).remove(any())` |
| `verify(mock, atLeast(n))` | 验证至少调用 n 次 | `verify(list, atLeast(1)).size()` |
| `verify(mock, atMost(n))` | 验证最多调用 n 次 | `verify(list, atMost(5)).add("item")` |
| `verifyNoMoreInteractions(mock)` | 验证无未验证的调用 | `verifyNoMoreInteractions(list)` |
| `eq(value)` | 精确匹配参数 | `verify(repo).save(eq(user))` |
| `any()` | 匹配任意参数 | `verify(service).method(any())` |
| `isNull()` | 匹配 null | `verify(list).add(isNull())` |

---

## 七、一句话总结

- **`verify()`**：单元测试的核心，验证"发生了什么交互"
- **`never()`**：防御性断言，验证"没有发生不该交互"
- **`eq()`**：参数精确匹配，确保"传入了正确的值"

**最佳实践**：用 `verify()` 验证关键路径，用 `never()` 防御错误分支，用 `eq()` 确保参数正确。
