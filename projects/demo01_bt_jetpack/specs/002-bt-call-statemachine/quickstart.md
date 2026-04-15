# Quickstart: 车载蓝牙电话通话状态机 Demo

**Branch**: `002-bt-call-statemachine` | **Date**: 2026-04-03

## 前置条件

- Android Studio（推荐 Hedgehog 2023.1+ 或更新版本）
- JDK 17+
- Android SDK，已安装 API 29+ 平台

## 构建与运行

```bash
# 进入项目目录
cd UT/projects/demo01_bt_jetpack

# 构建 debug APK
./gradlew assembleDebug

# 安装到连接的设备/模拟器
./gradlew installDebug
```

或直接在 Android Studio 中打开 `demo01_bt_jetpack` 目录，点击 Run 按钮。

## 项目结构

```
demo01_bt_jetpack/
├── prompt.md                              ← 需求描述文件
├── specs/                                 ← speckit 生成的规格文档
├── app/
│   ├── build.gradle                       ← 构建配置（含测试依赖预留）
│   └── src/
│       └── main/
│           ├── java/com/example/btphone/
│           │   ├── model/                 ← CallState 枚举、RawState 常量
│           │   ├── callback/              ← HfpCallback 接口
│           │   ├── client/                ← IHfpClient 接口 + FakeHfpClient 实现
│           │   ├── viewmodel/             ← BluetoothPhoneViewModel（状态机核心）
│           │   └── ui/                    ← MainActivity
│           └── res/                       ← 布局和资源文件
└── build.gradle                           ← 根构建文件
```

## Demo 使用流程

1. **启动应用** → 界面分为上下两个区域
2. **模拟蓝牙连接** → 点击下方控制区的"连接"按钮，上方显示"已连接 + 设备名"
3. **模拟来电** → 输入来电号码，点击"模拟来电"，上方显示来电状态
4. **接听/拒接** → 点击"接听"进入通话，或"拒接"回到空闲
5. **拨号** → 输入号码，点击"拨号"，进入拨号中状态
6. **模拟对方接听** → 点击"对方接听"，进入通话中
7. **保持/恢复** → 通话中点"保持"，保持中点"恢复"
8. **挂断** → 点击"挂断"回到空闲
9. **模拟断连** → 在任意状态下点"断开"，系统强制回到空闲

## 后续：编写单元测试

测试依赖已在 `build.gradle` 中预留：

```groovy
// JUnit5
testImplementation 'org.junit.jupiter:junit-jupiter:5.x.x'
// Mockito
testImplementation 'org.mockito:mockito-core:5.x.x'
// arch-core-testing（LiveData 同步测试支持）
testImplementation 'androidx.arch.core:core-testing:2.x.x'
```

测试要点：
- **测试目标**：`BluetoothPhoneViewModel`（业务决策层）
- **Mock 对象**：`IHfpClient`（通过 Mockito Mock）
- **Executor**：测试中使用 `Runnable::run` 同步执行器
- **LiveData 断言**：配合 `InstantTaskExecutorRule` 使 LiveData 在测试中同步更新
- **覆盖率目标**：80%，主要来自状态转移路径和异常防护分支
