这是一个系统且通俗易懂的 JUnit 4/5 教程。我将从最基础的概念讲起，通过实例带你逐步掌握单元测试的核心技能。

---

# JUnit 4/5 系统教程：从入门到精通

## 第一部分：单元测试基础
在开始写代码之前，我们先搞清楚“为什么”和“是什么”。

### 1. 什么是单元测试？
**单元测试（Unit Testing）** 是对软件中最小的可测试单元（通常是一个方法或一个类）进行验证，确保它按照预期工作。

**生活类比：** 就像造车时，工厂不会等整车装完才测试轮胎耐不耐磨，而是会先单独对轮胎进行压力测试。

### 2. 为什么要写单元测试？
*   **保命符（回归测试）：** 你修改了旧代码，怎么知道没把旧功能搞坏？跑一遍单元测试就知道了。
*   **文档：** 好的单元测试就是活文档，看测试用例就知道这个方法应该怎么用、抛什么异常。
*   **改善设计：** 难写测试的代码通常不是好代码，逼着你去解耦。

### 3. JUnit 简介
JUnit 是 Java 界最主流的单元测试框架。
*   **JUnit 4:** 经典版本，目前仍广泛存在于老项目中。
*   **JUnit 5 (Jupiter):** 现代版本，基于 Java 8，功能更强大，架构更灵活。

---

## 第二部分：JUnit 4 教程

### 1. 环境搭建 (Maven)
在 `pom.xml` 中添加依赖：
```xml
<dependency>
    <groupId>junit</groupId>
    <artifactId>junit</artifactId>
    <version>4.13.2</version>
    <scope>test</scope>
</dependency>
```

### 2. 核心注解与生命周期
假设我们要测试一个简单的 `Calculator` 类：

```java
// 这是我们的被测类
public class Calculator {
    public int add(int a, int b) { return a + b; }
    public int divide(int a, int b) { return a / b; }
}
```

现在编写测试类 `CalculatorTest`：

```java
import org.junit.*;

public class CalculatorTest {

    // 1. 在所有测试方法运行前执行一次（必须是 static）
    @BeforeClass
    public static void initAll() {
        System.out.println("连接数据库/加载配置（只做一次）");
    }

    // 2. 在每个测试方法运行前执行
    @Before
    public void init() {
        System.out.println("初始化测试数据");
    }

    // 3. 测试方法
    @Test
    public void testAdd() {
        Calculator calculator = new Calculator();
        int result = calculator.add(1, 2);
        // 断言：验证结果是否等于 3
        Assert.assertEquals(3, result);
    }
    
    // 测试期望的异常
    @Test(expected = ArithmeticException.class)
    public void testDivideByZero() {
        Calculator calculator = new Calculator();
        calculator.divide(1, 0); // 这里会抛出异常，但是因为 expected，所以测试通过
    }

    // 4. 在每个测试方法运行后执行
    @After
    public void tearDown() {
        System.out.println("清理数据");
    }

    // 5. 在所有测试方法运行后执行一次（必须是 static）
    @AfterClass
    public static void tearDownAll() {
        System.out.println("断开数据库");
    }
}
```

### 3. JUnit 4 断言 (Assert)
断言是测试的核心，用来判断“实际结果”是否符合“预期结果”。

| 方法 | 说明 |
| :--- | :--- |
| `assertEquals(expected, actual)` | 比较两个值是否相等 |
| `assertTrue(condition)` | 验证条件是否为真 |
| `assertFalse(condition)` | 验证条件是否为假 |
| `assertNull(object)` | 验证对象是否为 Null |
| `assertNotNull(object)` | 验证对象是否不为 Null |
| `fail()` | 直接让测试失败 |

---

## 第三部分：JUnit 5 (Jupiter) 教程
**JUnit 5 是目前的主流推荐。** 它的架构更清晰，支持 Java 8 的 Lambda 表达式。

### 1. 环境搭建 (Maven)
JUnit 5 需要导入 `junit-jupiter`（新版本只需要这一个聚合依赖即可）：

```xml
<dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>5.10.0</version>
    <scope>test</scope>
</dependency>
```

### 2. 核心注解与生命周期 (对比 JUnit 4)
注意包名变了（`org.junit.jupiter.api`），注解也更语义化了。

```java
import org.junit.jupiter.api.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class) // 允许指定执行顺序
public class CalculatorTestJunit5 {

    private Calculator calculator;

    // 对应 JUnit 4 的 @BeforeClass
    @BeforeAll
    static void initAll() {
        System.out.println("--- @BeforeAll：只运行一次 ---");
    }

    // 对应 JUnit 4 的 @Before
    @BeforeEach
    void init() {
        System.out.println("@BeforeEach：每个测试前运行");
        calculator = new Calculator(); // 每次都new一个新的，防止测试间互相影响
    }

    @Test
    @DisplayName("测试加法功能") // 自定义显示名字，这在 JUnit 4 没有
    @Order(1) // 定义执行顺序
    void testAdd() {
        int result = calculator.add(2, 3);
        Assertions.assertEquals(5, result);
    }

    @Test
    @Disabled("待修复，暂时跳过") // 对应 JUnit 4 的 @Ignore
    void testBuggyCode() {
        // 这个测试不会被运行
    }

    @Test
    @DisplayName("测试除法异常")
    void testDivideByZero() {
        // JUnit 5 推荐使用 assertThrows 来测试异常，更灵活
        Assertions.assertThrows(ArithmeticException.class, () -> {
            calculator.divide(1, 0);
        });
    }

    @AfterEach
    void tearDown() {
        System.out.println("@AfterEach：每个测试后运行\n");
    }

    @AfterAll
    static void tearDownAll() {
        System.out.println("--- @AfterAll：全部结束 ---");
    }
}
```

### 3. JUnit 5 强大的断言 (Assertions)
JUnit 5 的断言在 `org.junit.jupiter.api.Assertions`，并且支持 Lambda 表达式。

```java
import static org.junit.jupiter.api.Assertions.*;

@Test
void testAssertionsDemo() {
    // 1. 标准断言
    assertEquals(4, 2 + 2);
    assertTrue(5 > 0);

    // 2. 带错误消息的断言 (只有失败时才会构建字符串，性能更好)
    // 旧写法：assertEquals("Msg", expected, actual);
    // 新写法：
    assertEquals(4, 2 + 2, () -> "计算失败，这里是昂贵的错误信息生成逻辑");

    // 3. 组合断言 (所有断言都会执行，不会在第一个失败时停下)
    assertAll("数字属性",
        () -> assertEquals(4, 2 + 2),
        () -> assertTrue(5 > 0),
        () -> assertNotNull(new Object())
    );
}
```

---

## 第四部分：进阶实战：参数化测试 (Parameterized Tests)
这是最实用的进阶功能。**场景：** 你想测试同一个方法，但是输入不同的参数（比如：测试加法，输入 (1,1)=2, (2,3)=5, (-1, 5)=4）。

你不想写 N 个一模一样的测试方法，这时候就用参数化测试。

### JUnit 5 参数化测试示例
首先需要加一个依赖（通常 `junit-jupiter` 已经包含了，没包含的话手动加）：

```java
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

public class ParameterTest {

    private final Calculator calculator = new Calculator();

    // 1. 简单来源：@ValueSource
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void testIsPositiveNumber(int number) {
        // 这个测试会运行 5 次，每次 number 取不同的值
        assertTrue(number > 0);
    }

    // 2. CSV 来源：@CsvSource (最常用，测试多入参)
    @ParameterizedTest
    @CsvSource({
        "1, 2, 3",    // a=1, b=2, expected=3
        "4, 5, 9",    // a=4, b=5, expected=9
        "10, 20, 30"
    })
    void testAddWithCsv(int a, int b, int expected) {
        assertEquals(expected, calculator.add(a, b));
    }
}
```

---

## 第五部分：单元测试最佳实践

### 1. 命名规范
测试方法名要清晰地表达**测试意图**。
*   **不好：** `testAdd1()`
*   **推荐：** `add_WhenInput1And2_Return3()` 或者 `testAddPositiveNumbers()`

### 2. F.I.R.S.T 原则
*   **F (Fast):** 测试要快，不要在单元测试里连真实数据库。
*   **I (Independent):** 测试之间不要互相依赖，执行顺序不影响结果。
*   **R (Repeatable):** 任何环境下都能重复运行。
*   **S (Self-Validating):** 自动验证，不要人工去看打印日志判断对错。
*   **T (Timely):** 及时写，理想情况是测试驱动开发（TDD）。

### 3. Mock 外部依赖
如果你的代码依赖了数据库、Redis 或者另一个微服务，不要真的去连。使用 **Mockito** 来模拟（Mock）这些外部依赖。

---

## 总结
1.  **JUnit 4:** 记住 `@Before` / `@After` 和 `Assert.assertEquals`。
2.  **JUnit 5:** 更现代，推荐使用。记住 `@BeforeEach` / `assertThrows` / `@DisplayName`。
3.  **参数化测试:** 用 `@ParameterizedTest` 减少重复代码。

需要我帮你针对具体的业务代码写一个测试示例吗？

---

# 更详细解释Junit5

只用**“工厂质检”**的生活例子来类比，从根儿上理解 JUnit 到底是怎么工作的。

---

## 第一步：先搞明白“我们到底在怕什么？”

假设你是个程序员，你写了一个**“超级简单的计算器”**源码：

```java
// 文件名：Calculator.java (这是我们的“产品”)
public class Calculator {
    // 功能：把两个数加起来
    public int add(int a, int b) {
        return a + b; // 看起来很完美，对吧？
    }
}
```

**第一天：** 你很开心，代码运行正常，`1+1=2`。

**第二天：** 需求变了，你要加个新功能“减法”。你改了代码文件，不小心手滑，把加法改成了这样：

```java
public int add(int a, int b) {
    return a - b; // 手滑写错了！变成减号了！
}
```

**恐怖的事情发生了：**
1.  **编译器不会报错**（因为语法是对的）。
2.  你如果不专门去测一下加法，你根本不知道自己把旧功能搞坏了。
3.  如果这代码上线了，用户算账时就会亏钱。

---

## 第二步：JUnit 是怎么当“质检员”的？（核心原理）

JUnit 本质上就是一个**“自动化的质检员”**。我们来看看它是怎么工作的，分为 4 个步骤。

### 1. 第一步：给产品贴“测试标签”（注解的作用）

你不能让质检员瞎摸，你得告诉它：“嘿，这几个步骤是用来质检的。”

在 JUnit 里，你写了另一个文件，专门用来放“质检清单”：

```java
// 文件名：CalculatorTest.java (这是我们的“质检清单”)
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CalculatorTest {

    // @Test 就是一张标签！意思是：“这是一条测试用例”
    @Test
    public void testAdd() {
        // ... 具体的质检步骤 ...
    }
}
```

**原理通俗解释：**
*   `@Test` 就像便利贴。JUnit 这个质检员一启动，就会扫描所有代码，**只运行贴了 `@Test` 便利贴的方法**。

---

### 2. 第二步：执行“三段式”质检（断言的原理）

这是最关键的一步。到底怎么才算“通过”？

我们把测试方法 `testAdd()` 填充满，它包含**绝对不能少的三步**：

```java
@Test
public void testAdd() {
    // 【第1步：准备】准备原材料和预期结果
    Calculator calc = new Calculator(); // 把产品造出来
    int input1 = 1;
    int input2 = 1;
    int expectResult = 2; // 我预期：1+1 必须等于 2

    // 【第2步：运行】调用你要测的那个方法
    int actualResult = calc.add(input1, input2); // 实际跑出来是多少？

    // 【第3步：检查】断言（Assert）
    // 核心逻辑：如果 预期 == 实际，就通过；否则，就报错！
    assertEquals(expectResult, actualResult); 
}
```

**原理通俗解释（核心！）：**
*   **assertEquals(预期, 实际)** 就是质检员的**“卡尺”**。
*   如果不相等，JUnit 就会**“拍桌子报错”**（抛出异常，显示红色）。
*   如果相等，JUnit 就会**“点点头”**（显示绿色）。

---

### 3. 第三步：眼见为实——模拟一次“捉虫”过程

我们来现场演示一下 JUnit 是怎么帮你发现 Bug 的。

**场景 A：代码是对的（正常情况）**
*   源码：`return a + b;`
*   运行测试：
    1.  预期是 2。
    2.  实际运行 `1+1` 得到 2。
    3.  `assertEquals(2, 2)` -> **匹配！绿灯通过。**

**场景 B：代码被改坏了（手滑写成减号）**
*   源码：`return a - b;` （Bug出现了）
*   运行测试：
    1.  预期还是 2。
    2.  实际运行 `1-1` 得到 0。
    3.  `assertEquals(2, 0)` -> **不匹配！JUnit 立刻抛出异常，红灯报错！**
    4.  报错信息大概长这样：`Expected: 2, Actual: 0`。

**你看！你根本不用自己去算，JUnit 自动帮你比对了。**

---

## 第三步：到底什么是“回归测试”？（这才是价值所在）

理解了上面的原理，“回归测试”就简单得不得了。

### 1. 回归测试的通俗定义
**回归测试就是：“把以前写过的测试用例，再重新全部跑一遍。”**

### 2. 完整的一天工作流（看JUnit是如何救命的）

**上午 10:00（写新功能）：**
你写好了 `add` 方法，并且写了 10 个测试用例（不仅测 1+1，还测负数、大数等），全部通过。你把这 10 个测试用例**保存**在了 `CalculatorTest.java` 文件里。

**下午 3:00（改代码）：**
你要加个新功能 `multiply`（乘法）。你在同一个文件里写代码，结果不小心碰坏了 `add` 方法的逻辑。

**下午 3:15（提交代码前）：**
你点了一下 IDEA 里的 **“Run All Tests”（运行所有测试）** 按钮。

**神奇的事情发生了（JUnit 工作流）：**
1.  JUnit 不管你现在关心的是乘法还是加法，它只认 `@Test` 标签。
2.  它把上午那 10 个旧的加法测试，连同你刚写的乘法测试，**全部、自动、快速地**跑了一遍。
3.  突然，第 3 个加法测试红灯亮了！
4.  你吓出一身冷汗，赶紧去看，发现了那个被手滑改掉的符号。
5.  你修复了 Bug，再点运行，**全绿！**

**这就是回归测试。**
*   你不需要记住以前的功能是怎么实现的。
*   你只需要保留好那些 `@Test` 方法。
*   JUnit 会自动帮你“回顾”过去，确保你“前进”的时候没有“倒退”（回归）。

---

## 第四步：JUnit 背后的“黑科技”（简单了解下原理）

为什么 JUnit 能自动找到那些方法并运行？这靠的是 Java 的 **反射（Reflection）** 机制。

你可以把反射想象成**“透视眼”**：

1.  **扫描：** 当你启动 JUnit 时，它会拿着 `@Test` 这个注解当线索，在你的代码包里翻箱倒柜。
2.  **实例化：** 找到 `CalculatorTest` 类后，它自动 `new` 了一个测试类的对象。
3.  **调用：** 找到贴了标签的方法，强行调用它（不管你这个方法是 public 还是 private，反射都能调）。
4.  **捕获异常：** 如果 `assertEquals` 失败了，它会抛出一个特殊的 `AssertionError` 异常。JUnit 捕获到这个异常，就标记为“失败”；如果没捕获到异常，就标记为“通过”。

---

## 总结：一句话讲透 JUnit 范式

**JUnit 干的事儿就是：**
> 你先写好**“标准答案”**（预期结果），然后用 `@Test` 把它保护起来。以后每次改代码，JUnit 都自动把你的代码**“重新做一遍题”**，并和**“标准答案”**比对。一旦不一样，立刻报警。

这就是为什么它能“确保代码按预期工作”，也是为什么它能做“回归测试”。

现在再回头看之前的代码例子，是不是觉得逻辑非常清晰了？

---

# Junit5常用注解、接口、关键字、写法、模版

这是一份 **JUnit 5 核心工具包**，包含最常用的注解、写法、模版和示例。我会把每个知识点拆成 **“是什么”、“怎么写”、“为什么这么用”** 三部分。

---

## 0. 环境准备 (Maven)
先确保你能跑起来。在 `pom.xml` 中引入：
```xml
<dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>5.10.0</version>
    <scope>test</scope>
</dependency>
```

---

## 1. 核心：生命周期注解
这些注解控制测试在“什么时候”运行。

### 1.1 注解列表
| 注解 | 作用 | 记忆点 |
| :--- | :--- | :--- |
| `@Test` | 标记这是一个测试方法 | **核心标签**，没它就不是测试 |
| `@BeforeEach` | 在**每个**测试方法**前**运行 | 初始化数据（如 new 对象） |
| `@AfterEach` | 在**每个**测试方法**后**运行 | 清理数据（如删临时文件） |
| `@BeforeAll` | 在**所有**测试方法**前**运行**一次** (必须 static) | 加载重资源（如连数据库） |
| `@AfterAll` | 在**所有**测试方法**后**运行**一次** (必须 static) | 释放资源（如断数据库） |

### 1.2 示例代码
```java
import org.junit.jupiter.api.*;

public class LifeCycleTest {

    // 1. 只运行一次，必须是 static
    @BeforeAll
    static void initConnection() {
        System.out.println("1. @BeforeAll：连接数据库（只做一次）");
    }

    // 2. 每次测试前都运行
    @BeforeEach
    void createObject() {
        System.out.println("2. @BeforeEach：准备测试数据");
    }

    // 3. 测试方法 1
    @Test
    void testOne() {
        System.out.println("   -> 执行测试 testOne");
    }

    // 4. 测试方法 2
    @Test
    void testTwo() {
        System.out.println("   -> 执行测试 testTwo");
    }

    // 5. 每次测试后都运行
    @AfterEach
    void clearData() {
        System.out.println("3. @AfterEach：清理数据\n");
    }

    // 6. 只运行一次，必须是 static
    @AfterAll
    static void closeConnection() {
        System.out.println("4. @AfterAll：断开数据库");
    }
}
```

### 1.3 执行结果（控制台输出）
```text
1. @BeforeAll：连接数据库（只做一次）
2. @BeforeEach：准备测试数据
   -> 执行测试 testOne
3. @AfterEach：清理数据

2. @BeforeEach：准备测试数据
   -> 执行测试 testTwo
3. @AfterEach：清理数据

4. @AfterAll：断开数据库
```

---

## 2. 核心：断言 (Assertions)
断言是**判断测试通过还是失败的唯一标准**。
*   如果断言通过，代码继续跑。
*   如果断言失败，直接抛出异常，测试标红。

### 2.1 常用断言写法
静态导入：`import static org.junit.jupiter.api.Assertions.*;`

| 写法 | 解释 |
| :--- | :--- |
| `assertEquals(预期值, 实际值)` | 最常用：判断两个值是否相等 |
| `assertTrue(布尔表达式)` | 判断是否为 true |
| `assertFalse(布尔表达式)` | 判断是否为 false |
| `assertNull(对象)` | 判断对象是否为空 |
| `assertNotNull(对象)` | 判断对象是否不为空 |
| `assertThrows(异常类, 可执行代码)` | **重点**：测试是否抛出了期望的异常 |
| `assertAll(一组断言)` | **进阶**：把多个断言打包，即使前面失败了，后面也会执行 |

### 2.2 示例代码（包含异常测试）
假设我们要测一个简单的用户登录逻辑：
```java
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

// 这是一个简单的业务类
class UserService {
    public boolean login(String username, String password) {
        if (username == null || password == null) {
            throw new IllegalArgumentException("参数不能为空");
        }
        return "admin".equals(username) && "123456".equals(password);
    }
}

// 这是测试类
public class AssertionTest {

    private final UserService userService = new UserService();

    // 1. 基础断言：测试登录成功
    @Test
    void testLoginSuccess() {
        boolean result = userService.login("admin", "123456");
        assertTrue(result); // 断言：结果必须是 true
    }

    // 2. 基础断言：测试登录失败
    @Test
    void testLoginFailure() {
        boolean result = userService.login("admin", "wrong_password");
        assertFalse(result); // 断言：结果必须是 false
    }

    // 3. 重点：测试异常 (assertThrows)
    @Test
    void testLoginWithNullThrowsException() {
        // 这行代码会抛出异常，我们不仅要它抛，还要确定抛的是 IllegalArgumentException
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            userService.login(null, "123456"); // 这里传 null
        });

        // 进阶：还可以验证异常的提示信息对不对
        assertEquals("参数不能为空", exception.getMessage());
    }
}
```

---

## 3. 利器：参数化测试 (@ParameterizedTest)
**场景：** 你想测试同一个方法，只是输入不同的参数（比如：测加法，测 (1,1)=2, (2,3)=5...）。不要写 N 个重复方法，用这个。

### 3.1 常用写法
需要配合“数据源”注解使用。

| 注解组合 | 适用场景 |
| :--- | :--- |
| `@ParameterizedTest` + `@ValueSource` | 单个参数（如：测试一堆数字是否为正数） |
| `@ParameterizedTest` + `@CsvSource` | 多个参数（如：输入 a 和 b，期望 c） |

### 3.2 示例代码（最常用的 @CsvSource）
```java
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

// 被测类：计算器
class Calculator {
    public int add(int a, int b) { return a + b; }
}

public class ParamTest {

    private final Calculator calculator = new Calculator();

    // 重点：@ParameterizedTest 代替 @Test
    // @CsvSource 里的每一行代表："参数1, 参数2, 预期结果"
    @ParameterizedTest
    @CsvSource({
        "1, 2, 3",      // 第1组数据
        "4, 5, 9",      // 第2组数据
        "10, 20, 30",   // 第3组数据
        "0, 0, 0",      // 第4组数据：边界值
        "-1, 5, 4"      // 第5组数据：负数
    })
    void testAdd(int inputA, int inputB, int expected) {
        // 这一个方法，会自动运行 5 次！
        int result = calculator.add(inputA, inputB);
        assertEquals(expected, result);
    }
}
```

---

## 4. 其他实用注解

### 4.1 @DisplayName - 自定义测试名
让测试报告看起来像人话，而不是方法名。
```java
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("用户登录模块测试") // 给类起名字
public class DisplayNameTest {

    @Test
    @DisplayName("测试输入正确的账号密码时登录成功") // 给方法起名字
    void testLoginSuccess() {
        // ...
    }
}
```

### 4.2 @Disabled - 跳过测试
暂时不想跑这个测试（比如功能还没写完），但又不想删掉代码。
```java
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class DisabledTest {

    @Test
    @Disabled("因为接口还没开发完，暂时跳过此测试")
    void testNotReady() {
        // 这段代码不会被执行
    }
}
```

---

## 5. 终极：JUnit 5 标准模版
你可以直接复制下面的代码作为你的测试类模版，把业务逻辑填进去即可。

```java
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 标准 JUnit 5 测试类模版
 */
@DisplayName("这里写模块名称")
public class StandardTemplateTest {

    // 声明被测对象
    // private YourService yourService;

    // 1. 初始化所有测试的资源 (只执行一次)
    @BeforeAll
    static void initAll() {
        // 例如：加载配置文件
        System.out.println("--- 全局初始化 ---");
    }

    // 2. 初始化每个测试 (执行 N 次)
    @BeforeEach
    void init() {
        // 例如：new 一个新的对象，防止测试之间互相污染
        // yourService = new YourService();
        System.out.println("--- 准备测试数据 ---");
    }

    // --- 3. 测试区域 ---

    @Test
    @DisplayName("这里写：测试场景1_预期结果")
    void testScenario1() {
        // 3.1 准备数据 (Given)
        // int a = 1;

        // 3.2 执行操作 (When)
        // int result = yourService.doSomething(a);

        // 3.3 验证结果 (Then)
        // assertEquals(预期, result);
    }

    @ParameterizedTest
    @CsvSource({
        "值1, 值2, 预期1",
        "值3, 值4, 预期2"
    })
    @DisplayName("这里写：参数化测试场景")
    void testScenarioWithParams(String input, String expected) {
        // 直接使用 input 和 expected 进行测试
    }

    @Test
    @DisplayName("这里写：测试异常场景")
    void testException() {
        // assertThrows(某某异常.class, () -> {
        //     yourService.doSomethingBad();
        // });
    }

    // --- 测试区域结束 ---

    // 4. 清理每个测试 (执行 N 次)
    @AfterEach
    void tearDown() {
        System.out.println("--- 清理数据 ---");
    }

    // 5. 清理所有资源 (只执行一次)
    @AfterAll
    static void tearDownAll() {
        System.out.println("--- 全局清理 ---");
    }
}
```

---

## 总结
1.  **生命周期：** 用 `@BeforeEach` 准备对象，保证测试之间互不干扰。
2.  **断言：** 用 `assertEquals` 测值，用 `assertThrows` 测异常。
3.  **效率：** 用 `@ParameterizedTest` + `@CsvSource` 对付多组数据。
4.  **规范：** 用 `@DisplayName` 让报告更易读。
---

# espresso和JUnit以及Mockito

在**Android 开发**中，**JUnit + Mockito + Espresso** 是**标配的测试组合**，但三者的配合有明确的**分层边界**——核心遵循**测试金字塔**原则：
- 底层**业务/数据层**：纯**本地单元测试**（跑在JVM，速度极快），仅用 **JUnit + Mockito**（占测试总量70%+）；
- 上层**UI层**（Activity/Fragment/Compose）：**Android仪器化测试**（跑在设备/模拟器），用 **Espresso + JUnit + Mockito**（占比20%左右）；
- 极少的端到端测试占比10%。

简单说：**Espresso 是Android专属的UI测试框架，不会出现在纯Java/Kotlin的单元测试中，仅在Android UI自动化测试中与JUnit+Mockito配合**；而JUnit+Mockito是所有Android测试的**基础底座**。

### 一、先明确三者的**精准分工**（核心前提，避免混淆）
| 框架       | 定位                  | 测试类型                | 核心作用                                                                 | 运行环境       |
|------------|-----------------------|-------------------------|--------------------------------------------------------------------------|----------------|
| **JUnit4/5** | 测试基础框架          | 所有Android测试         | 提供测试注解（@Test/@BeforeEach）、测试运行、断言基础                     | JVM/设备/模拟器 |
| **Mockito**  | 模拟框架              | 所有Android测试         | 解耦外部依赖（网络/数据库/SharedPreferences），造**假对象/假数据**         | JVM/设备/模拟器 |
| **Espresso** | Android专属UI测试框架 | 仅Android仪器化UI测试   | 模拟**用户真实操作**（点击/输入/滑动）、**校验UI状态**（显示/隐藏/文本）| 设备/模拟器    |

### 二、核心配合思想：**分层解耦测试**（基于Android主流MVVM架构）
Android开发几乎都用**MVVM**（Model-View-ViewModel）分层，这是三者配合的**核心范式**，核心原则：
> **测试某一层时，用Mockito Mock掉其所有下层依赖，让测试只关注当前层的逻辑/行为，不依赖真实环境；JUnit做测试基础，Espresso仅负责View层的用户操作和UI校验**。

#### 分层测试思想拆解（MVVM为例）
1. **Model层**（数据层：Repository/网络/数据库）：JUnit+Mockito，Mock掉Retrofit/ROOM，测试数据获取/解析逻辑；
2. **ViewModel层**（业务层）：JUnit+Mockito，Mock掉Repository，测试业务逻辑（数据加工/状态分发）；
3. **View层**（UI层：Activity/Fragment/Compose）：**Espresso+JUnit+Mockito**，Mock掉ViewModel（最关键），测试**用户操作→UI响应**的正确性（不依赖真实业务/数据）。

### 三、常用配合范式（分2类，覆盖90%开发场景）
#### 范式1：纯本地单元测试（JUnit+Mockito）—— 占比最高，无Espresso
**适用场景**：测试ViewModel/Repository/工具类（非UI代码），跑在JVM，速度毫秒级，是单元测试的核心。
**核心思想**：Mock掉所有Android系统依赖/外部依赖，让代码脱离Android环境运行。

#### 范式2：Android仪器化UI测试（Espresso+JUnit+Mockito）—— 三者配合的核心场景
**适用场景**：测试Activity/Fragment的UI行为（用户点击按钮→是否跳转到下一页/是否显示正确文本）。
**核心思想**：
1. 用Mockito **Mock掉View层的直接依赖（ViewModel）**，让UI测试**不依赖真实业务逻辑/数据**，只关注「用户操作」和「UI反馈」；
2. 用JUnit提供测试生命周期（@BeforeEach初始化）；
3. 用Espresso模拟用户操作（perform(click())）+ 校验UI状态（check(matches(isDisplayed()))）。

### 四、完整可运行示例（基于Android MVVM）
以**“用户登录”**场景为例，实现**ViewModel本地单元测试（JUnit+Mockito）** + **Activity UI测试（Espresso+JUnit+Mockito）**，覆盖三者配合的核心用法。

#### 前置准备：Gradle依赖配置（Android Project build.gradle）
需同时引入三者依赖，区分**test**（本地单元测试）和**androidTest**（仪器化测试）目录：
```gradle
dependencies {
    // 1. JUnit5 核心（本地+仪器化）
    testImplementation 'org.junit.jupiter:junit-jupiter-api:5.9.2'
    testRuntimeOnly 'org.junit.jupiter:junit-jupiter-engine:5.9.2'
    androidTestImplementation 'org.junit.jupiter:junit-jupiter-api:5.9.2'

    // 2. Mockito 核心+Android支持（本地+仪器化）
    testImplementation 'org.mockito:mockito-core:5.6.0'
    testImplementation 'org.mockito:mockito-junit-jupiter:5.6.0'
    androidTestImplementation 'org.mockito:mockito-android:5.6.0'

    // 3. Espresso 核心（仅仪器化UI测试）
    androidTestImplementation 'androidx.test.espresso:espresso-core:3.5.1'
    androidTestImplementation 'androidx.test.ext:junit:1.1.5'
    // Activity场景测试规则
    androidTestImplementation 'androidx.test:rules:1.5.0'
    androidTestImplementation 'androidx.test:runner:1.5.2'

    // 4. MVVM基础依赖（示例用）
    implementation 'androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2'
    implementation 'androidx.appcompat:appcompat:1.6.1'
}
```

#### 步骤1：编写MVVM业务代码（登录场景）
##### 1.1 数据层：Repository（模拟网络登录）
```kotlin
// 登录请求参数
data class LoginRequest(val username: String, val password: String)
// 登录结果
sealed class LoginResult {
    data class Success(val msg: String) : LoginResult()
    data class Error(val msg: String) : LoginResult()
}

// 登录仓库（模拟网络依赖）
interface LoginRepository {
    suspend fun login(request: LoginRequest): LoginResult
}

class LoginRepositoryImpl : LoginRepository {
    override suspend fun login(request: LoginRequest): LoginResult {
        // 真实场景：调用Retrofit接口
        return if (request.username == "admin" && request.password == "123456") {
            LoginResult.Success("登录成功")
        } else {
            LoginResult.Error("账号或密码错误")
        }
    }
}
```

##### 1.2 业务层：ViewModel（依赖Repository，处理登录业务）
```kotlin
import androidx.lifecycle.ViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class LoginViewModel(private val repository: LoginRepository) : ViewModel() {
    // UI可观察的登录状态（文本提示）
    val loginState = MutableLiveData<String>("")
    // 登录按钮是否可点击（模拟加载状态）
    val loginBtnEnable = MutableLiveData<Boolean>(true)

    // 登录方法（供View层调用）
    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            loginState.value = "账号或密码不能为空"
            return
        }
        // 加载中：按钮不可点击
        loginBtnEnable.value = false
        viewModelScope.launch {
            val result = repository.login(LoginRequest(username, password))
            // 加载完成：按钮可点击
            loginBtnEnable.value = true
            // 分发状态到UI
            loginState.value = when (result) {
                is LoginResult.Success -> result.msg
                is LoginResult.Error -> result.msg
            }
        }
    }
}
```

##### 1.3 UI层：LoginActivity（View层，依赖ViewModel，含核心UI控件）
布局文件`activity_login.xml`（核心控件）：
```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:padding="20dp">

    <EditText
        android:id="@+id/et_username"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:hint="请输入账号"/>

    <EditText
        android:id="@+id/et_password"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:hint="请输入密码"
        android:inputType="textPassword"/>

    <Button
        android:id="@+id/btn_login"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="登录"/>

    <TextView
        android:id="@+id/tv_state"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="20dp"/>

</LinearLayout>
```

Activity代码：
```kotlin
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider

class LoginActivity : AppCompatActivity() {
    private lateinit var viewModel: LoginViewModel
    private lateinit var etUsername: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var tvState: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        initView()
        // 初始化ViewModel（真实场景用ViewModelFactory注入Repository）
        val repository = LoginRepositoryImpl()
        viewModel = ViewModelProvider(this) {
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LoginViewModel(repository) as T
                }
            }
        }.get(LoginViewModel::class.java)
        // 观察ViewModel的状态，更新UI
        observeViewModel()
        // 登录按钮点击事件
        btnLogin.setOnClickListener {
            val username = etUsername.text.toString()
            val password = etPassword.text.toString()
            viewModel.login(username, password)
        }
    }

    private fun initView() {
        etUsername = findViewById(R.id.et_username)
        etPassword = findViewById(R.id.et_password)
        btnLogin = findViewById(R.id.btn_login)
        tvState = findViewById(R.id.tv_state)
    }

    private fun observeViewModel() {
        // 观察登录状态文本
        viewModel.loginState.observe(this) { state ->
            tvState.text = state
        }
        // 观察登录按钮是否可点击
        viewModel.loginBtnEnable.observe(this) { enable ->
            btnLogin.isEnabled = enable
        }
    }
}
```

#### 步骤2：纯本地单元测试（JUnit5+Mockito）—— 测试ViewModel（无Espresso）
**测试目录**：`src/test/java/包名/`（本地单元测试，跑在JVM）
**核心思想**：Mock掉ViewModel的依赖`LoginRepository`，模拟仓库的返回结果，测试ViewModel的业务逻辑是否正确（状态分发/按钮状态变化）。
```kotlin
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.Observer
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.verify

// 开启Mockito支持（JUnit5）
@ExtendWith(MockitoExtension::class)
class LoginViewModelTest {
    // Mock掉ViewModel的下层依赖：LoginRepository
    @Mock
    private lateinit var mockRepo: LoginRepository
    // 被测对象：LoginViewModel（注入Mock的Repo）
    private lateinit var viewModel: LoginViewModel
    // 模拟Observer，监听ViewModel的LiveData
    @Mock
    private lateinit var stateObserver: Observer<String>
    @Mock
    private lateinit var btnEnableObserver: Observer<Boolean>

    @BeforeEach
    fun init() {
        // 初始化被测对象
        viewModel = LoginViewModel(mockRepo)
        // 绑定Observer到LiveData
        viewModel.loginState.observeForever(stateObserver)
        viewModel.loginBtnEnable.observeForever(btnEnableObserver)
    }

    // 测试1：账号为空，ViewModel返回正确提示
    @Test
    fun `login when username is blank then show tip`() {
        // 执行方法
        viewModel.login("", "123456")
        // 断言：登录状态为“账号或密码不能为空”
        verify(stateObserver).onChanged("账号或密码不能为空")
        // 断言：按钮仍可点击
        verify(btnEnableObserver).onChanged(true)
    }

    // 测试2：登录成功，ViewModel分发成功状态+按钮状态恢复
    @Test
    fun `login when request success then show success msg`() = runTest {
        // 核心：Mockito模拟Repo的返回结果
        val mockRequest = LoginRequest("admin", "123456")
        `when`(mockRepo.login(mockRequest)).thenReturn(LoginResult.Success("登录成功"))

        // 执行登录方法
        viewModel.login("admin", "123456")

        // 断言1：加载中，按钮不可点击
        verify(btnEnableObserver).onChanged(false)
        // 断言2：登录成功，状态文本为“登录成功”
        verify(stateObserver).onChanged("登录成功")
        // 断言3：加载完成，按钮恢复可点击
        verify(btnEnableObserver).onChanged(true)
    }

    // 测试3：登录失败，ViewModel分发失败状态
    @Test
    fun `login when request error then show error msg`() = runTest {
        // MockRepo返回失败结果
        val mockRequest = LoginRequest("admin", "123")
        `when`(mockRepo.login(mockRequest)).thenReturn(LoginResult.Error("账号或密码错误"))

        // 执行方法
        viewModel.login("admin", "123")

        // 断言：状态文本为错误提示
        verify(stateObserver).onChanged("账号或密码错误")
    }
}
```

#### 步骤3：仪器化UI测试（Espresso+JUnit5+Mockito）—— 三者配合核心
**测试目录**：`src/androidTest/java/包名/`（仪器化测试，跑在设备/模拟器）
**核心思想**：
1. 用**Mockito Mock掉LoginViewModel**，让UI测试不依赖真实的Repository/网络；
2. 用**JUnit**做测试初始化（@BeforeEach）；
3. 用**Espresso**模拟用户操作（输入账号/点击按钮）+ 校验UI控件状态（文本显示/按钮是否可点击）。

```kotlin
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.typeText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.LooperMode

// 1. 开启Mockito支持 2. 运行在AndroidJUnit4（Espresso要求）
@ExtendWith(MockitoExtension::class)
class LoginActivityTest {
    // 启动LoginActivity的规则（Espresso核心）
    private lateinit var scenario: ActivityScenario<LoginActivity>
    // Mock掉View层的核心依赖：LoginViewModel
    @Mock
    private lateinit var mockViewModel: LoginViewModel

    @BeforeEach
    fun init() {
        // 启动Activity
        scenario = ActivityScenario.launch(LoginActivity::class.java)
        // 【关键】将Mock的ViewModel注入到Activity中（真实场景用DI框架如Hilt更优雅）
        scenario.onActivity { activity ->
            // 替换Activity中的viewModel为Mock对象
            activity.viewModel = mockViewModel
        }
    }

    // 测试1：用户点击空账号登录，UI显示“账号或密码不能为空”（Espresso模拟用户操作）
    @Test
    fun `click login when username is blank then show tip`() {
        // Espresso模拟用户操作：1. 密码输入123456 2. 点击登录按钮
        onView(withId(R.id.et_password)).perform(typeText("123456"))
        onView(withId(R.id.btn_login)).perform(click())

        // Espresso校验UI：文本框显示“账号或密码不能为空”
        onView(withId(R.id.tv_state)).check(matches(withText("账号或密码不能为空")))
        // 校验：登录按钮仍可点击
        onView(withId(R.id.btn_login)).check(matches(isEnabled()))
    }

    // 测试2：Mock ViewModel返回登录成功，UI显示“登录成功”
    @Test
    fun `login success then show success msg`() {
        // 核心：Mockito模拟ViewModel的登录状态（不依赖真实业务）
        `when`(mockViewModel.loginState.value).thenReturn("登录成功")
        `when`(mockViewModel.loginBtnEnable.value).thenReturn(true)

        // Espresso模拟用户操作：输入账号密码+点击登录
        onView(withId(R.id.et_username)).perform(typeText("admin"))
        onView(withId(R.id.et_password)).perform(typeText("123456"))
        onView(withId(R.id.btn_login)).perform(click())

        // 校验UI：状态文本显示“登录成功”
        onView(withId(R.id.tv_state)).check(matches(withText("登录成功")))
    }

    // 测试3：Mock ViewModel加载中，UI按钮不可点击
    @Test
    fun `login loading then btn disable`() {
        // MockViewModel的按钮状态为false（加载中）
        `when`(mockViewModel.loginBtnEnable.value).thenReturn(false)

        // 模拟用户点击登录
        onView(withId(R.id.btn_login)).perform(click())

        // 校验UI：按钮不可点击
        onView(withId(R.id.btn_login)).check(matches(not(isEnabled())))
    }
}
```

### 五、Espresso+JUnit+Mockito 配合的**核心范式（UI测试）**
基于上面的示例，提炼出Android UI测试的**通用模板**，所有页面的UI测试都可以复用：
```kotlin
// 1. 开启Mockito支持
@ExtendWith(MockitoExtension::class)
class XxxActivityTest {
    // 2. 声明Activity场景+Mock的ViewModel/Repository
    private lateinit var scenario: ActivityScenario<XxxActivity>
    @Mock private lateinit var mockViewModel: XxxViewModel

    // 3. 初始化：启动Activity+注入Mock对象
    @BeforeEach
    fun init() {
        scenario = ActivityScenario.launch(XxxActivity::class.java)
        scenario.onActivity { activity ->
            activity.viewModel = mockViewModel // 注入Mock依赖
        }
    }

    // 4. 测试用例：Espresso模拟操作 + Mockito模拟数据 + 校验UI
    @Test
    fun `用户操作xxx 则UI显示xxx`() {
        // 步骤1：Mockito模拟ViewModel/Repository的返回结果/状态
        `when`(mockViewModel.xxxState.value).thenReturn(xxxValue)

        // 步骤2：Espresso模拟用户真实操作（点击/输入/滑动）
        onView(withId(R.id.xxx_view)).perform(xxxAction) // 如click()/typeText()

        // 步骤3：Espresso校验UI状态（显示/文本/可点击）
        onView(withId(R.id.xxx_view)).check(matches(xxxMatcher)) // 如withText()/isDisplayed()
    }
}
```

### 六、最佳实践（避坑关键）
1. **分层Mock，不跨层Mock**：UI测试只Mock**ViewModel**，不Mock底层的Repository/网络；单元测试只Mock当前层的直接依赖，避免Mock过深导致测试失去意义。
2. **Espresso只关注UI，不关注业务**：UI测试的用例设计围绕**用户行为**（点击/输入），而非业务逻辑；业务逻辑交给ViewModel的单元测试验证。
3. **本地单元测试优先**：能跑在JVM的代码（ViewModel/Repository）绝不写仪器化测试，本地测试速度是仪器化测试的100倍以上。
4. **Espresso避免硬等待**：用Espresso的`IdlingResource`处理异步操作（如网络请求），不要用`Thread.sleep()`，保证测试稳定性。
5. **Mockito模拟LiveData**：测试MVVM时，用`InstantTaskExecutorRule`让LiveData在主线程执行，避免协程/生命周期导致的测试失败。

### 七、总结
1. **配合频率**：在Android开发中是**标配**，无Espresso则无法做UI自动化测试，无JUnit+Mockito则无法解耦依赖，测试会变得脆弱（依赖真实环境）；
2. **核心思想**：**分层解耦，各司其职**——JUnit做底座，Mockito解耦依赖，Espresso管UI操作和校验；
3. **核心范式**：基于MVVM的分层测试，本地单元测试（JUnit+Mockito）覆盖业务层，仪器化测试（Espresso+JUnit+Mockito）覆盖UI层，遵循测试金字塔。

这套组合不仅是Android官方推荐的测试方案，也是大厂实际开发中的标准用法，掌握后能高效保障代码质量（回归测试+逻辑验证+UI行为验证）。