# 背景
  1. 最终目标：在车机环境下，对蓝牙电话模块做覆盖率达到80%的单元测试
  2. 现状：因为我不了解蓝牙电话，和单元测试，需要学习，所以需要一个demo来辅助学习
  3. 学习场景：**车载蓝牙电话通话模块**——100%贴合 Lifecycle/ViewModel/LiveData 核心设计
  4. 知识储备：已学习 `JUnit_Mockito/` 下的蓝牙电话单测指南、Jetpack 单测指南、Mockito 核心方法详解，以及 `Q&A01.md`（遗留代码测试策略）和 `Q&A02.md`（开源项目参考）

# 任务
  1. 目标：生成一个 demo APK，**模拟**车机环境下蓝牙电话的**通话状态机**
  2. 性质：这是一个**学习用 demo**，不对接真实蓝牙硬件，用 Fake/模拟实现替代底层系统调用
  3. 最终用途：基于此 demo 的业务代码练习写 JUnit5 + Mockito 单元测试，冲击 80% 覆盖率
  4. **聚焦范围**：本次只做**通话状态机**这一个核心，联系人匹配、通话记录、音频焦点等功能暂不实现

# 要求

## 一、核心设计原则
  1. **贴合 Lifecycle/ViewModel/LiveData 核心设计、工业级真实应用、举一反三性拉满**
  2. **可测试性优先**：所有业务逻辑必须可在纯 JVM 环境下测试（不依赖 Android 设备/模拟器）
  3. **接口隔离**：蓝牙外部依赖通过接口封装，业务层只依赖接口
  4. **依赖注入**：被测类通过构造函数注入依赖（不在内部 new），方便测试时替换为 Mock/Fake

## 二、技术栈约束
  1. **语言**：Java（不用 Kotlin）
  2. **最低兼容**：Android 10（API 29）
  3. **Jetpack 组件**：Lifecycle + ViewModel + LiveData（核心三件套）
  4. **构建工具**：Gradle + Android Gradle Plugin（兼容 Android 10）
  5. **UI 框架**：原生 Android View（XML 布局），不用 Compose

## 三、架构分层要求

  必须遵循三层分离架构，层次从上到下：

  ```
  ┌─────────────────────────────────────────────────┐
  │  UI 层（Activity）                                │  ← 观察 LiveData、展示状态、转发用户操作
  ├─────────────────────────────────────────────────┤
  │  业务决策层（ViewModel + 通话状态机）               │  ← 单元测试主战场（80%覆盖率来自这里）
  ├─────────────────────────────────────────────────┤
  │  适配层（IHfpClient 接口 + Fake 实现）             │  ← 封装蓝牙外部依赖
  └─────────────────────────────────────────────────┘
  ```

## 四、接口抽象要求

  业务层必须依赖以下接口（而非具体实现），这些接口就是后续单测的 Mock 边界：

  ```java
  // 蓝牙 HFP 能力封装
  public interface IHfpClient {
      boolean isConnected();
      void registerCallback(HfpCallback callback);
      void unregisterCallback(HfpCallback callback);
      boolean dial(String number);
      boolean acceptCall();
      boolean rejectCall();
      boolean hangupCall();
  }

  // 蓝牙事件回调
  public interface HfpCallback {
      void onCallStateChanged(int rawState, String number);
      void onConnectionStateChanged(boolean connected, String deviceName);
  }
  ```

  - `Executor`：生产环境用线程池，测试用 `Runnable::run` 同步执行

## 五、通话状态机设计要求（本次核心）

  蓝牙电话的核心是**通话状态机**，demo 必须实现以下状态与转移：

  ```
  状态        │ 说明
  ──────────┼──────────────────
  IDLE       │ 空闲，无通话
  INCOMING   │ 有来电（振铃中）
  OUTGOING   │ 正在拨出（等待对方接听）
  ACTIVE     │ 通话中
  HELD       │ 通话保持
  ```

  关键状态转移规则：
  - IDLE → INCOMING：收到来电事件
  - IDLE → OUTGOING：用户拨号
  - INCOMING → ACTIVE：用户接听
  - INCOMING → IDLE：用户拒接 / 蓝牙断连
  - OUTGOING → ACTIVE：对方接听
  - OUTGOING → IDLE：拨号失败 / 用户取消 / 蓝牙断连
  - ACTIVE → IDLE：挂断 / 蓝牙断连
  - ACTIVE → HELD：通话保持
  - HELD → ACTIVE：通话恢复
  - **任何状态 → IDLE**：蓝牙断连时强制回到 IDLE 并释放所有资源

  异常防护要求（这些分支是单测覆盖率的关键来源）：
  - 重复事件去重：连续收到相同状态不重复处理
  - 回调失序兜底：非法状态转移不崩溃，保持当前状态或回到 IDLE
  - 断连后回调忽略：stop 后再收到回调不改变状态
  - stop 幂等：重复调用 stop 不崩溃、不重复释放

## 六、功能范围（聚焦状态机）

  | 序号 | 功能 | 说明 |
  |-----|------|------|
  | F1 | 蓝牙连接/断开 | 模拟连接/断开，显示连接状态和设备名 |
  | F2 | 来电 → 接听/拒接 | 状态 IDLE→INCOMING→ACTIVE 或 IDLE→INCOMING→IDLE |
  | F3 | 拨号 | 状态 IDLE→OUTGOING→ACTIVE 或 IDLE→OUTGOING→IDLE；号码校验（空/null 拒绝拨号） |
  | F4 | 挂断 | 通话中挂断，回到 IDLE |
  | F5 | 保持/恢复 | ACTIVE↔HELD |
  | F6 | 断连强制清理 | 任何状态下断连 → IDLE + 资源释放 |
  | F7 | 资源管理 | start 注册回调、stop 解绑回调 + 状态重置 |

## 七、Jetpack 三件套的使用要求

  **ViewModel**：
  - 通话状态机逻辑放在 ViewModel 中
  - 通过构造函数注入 `IHfpClient` 和 `Executor`
  - 提供 `start()` / `stop()` 方法管理生命周期

  **LiveData**：
  - 通话状态（`CallState`）通过 `LiveData<CallState>` 暴露给 UI
  - 连接状态（是否已连接 + 设备名）通过 `LiveData` 暴露给 UI
  - 当前通话号码通过 `LiveData<String>` 暴露给 UI

  **Lifecycle**：
  - Activity 观察 ViewModel 的 LiveData，根据状态切换 UI 显示
  - ViewModel 的 start/stop 与 Activity 的 Lifecycle 事件绑定（ON_START / ON_STOP）

## 八、UI 界面要求

  一个单页面 Activity 即可，分为两个区域：

  1. **状态展示区**（上半部分）：
     - 蓝牙连接状态 + 设备名
     - 当前通话状态文字（空闲/来电中/拨号中/通话中/保持中）
     - 当前通话号码
     - 操作按钮：接听、拒接、挂断、保持、恢复（根据当前状态动态显示/隐藏）

  2. **模拟控制区**（下半部分，因为是 demo 需要手动触发事件）：
     - 模拟蓝牙连接/断开
     - 模拟来电（输入来电号码）
     - 拨号（输入号码拨出）
     - 模拟对方接听（OUTGOING→ACTIVE）

## 九、Fake 实现要求

  - `FakeHfpClient`：实现 `IHfpClient` 接口，内部维护连接状态，通过公开方法模拟触发回调
  - **Fake 和接口要分开放**，后续单测时用 Mock 替换 Fake 即可

## 十、项目结构建议

  ```
  demo01_bt_jetpack/
  ├── prompt.md                          ← 本文件
  └── app/
      └── src/
          └── main/
              ├── java/com/example/btphone/
              │   ├── model/              ← CallState 枚举、RawState 常量
              │   ├── callback/           ← HfpCallback 接口
              │   ├── client/             ← IHfpClient 接口 + FakeHfpClient 实现
              │   ├── viewmodel/          ← BluetoothPhoneViewModel（状态机核心）
              │   └── ui/                 ← MainActivity
              └── res/                    ← 布局和资源
  ```

## 十一、项目要求
  1. 先不要生成配套的**完整单元测试代码**（JUnit5 + Mockito），后面我要自己练习写单元测试
  2. 但在 `build.gradle` 中预留好测试依赖配置（JUnit5 + Mockito + arch-core-testing），方便后续直接写测试
  3. 我说的举一反三不是要套用到其他模块比如车机媒体/空调或是手机播放器这些，而是说能够通过这个小demo能够入门车载蓝牙电话模块，我的需求从始至终都是在车载蓝牙模块，不需要考虑其他模块
  4. 该任务在 `UT\projects\demo01_bt_jetpack` 下进行，不要污染其他目录
  5. 代码注释使用**中文**，方便学习理解
  6. 关键业务逻辑处加注释说明**"为什么这么做"**（方便后续写单测时理解意图）
