# QUT - Android 学习项目

## 📚 项目简介

这是一个 Android 学习项目集合，专注于 **单元测试实践** 和 **现代 Android 架构**。目前包含一个车载蓝牙电话通话状态机 Demo，用于学习和实践 JUnit5 + Mockito 单元测试。

## 🎯 项目目标

- 学习 Jetpack 架构组件（Lifecycle + ViewModel + LiveData）
- 实践单元测试，目标覆盖率达到 80%
- 掌握可测试性设计原则
- 学习状态机设计模式

## 📁 项目结构

```
QUT/
├── projects/
│   └── demo01_bt_jetpack/    # 车载蓝牙电话状态机 Demo
├── aiGuide/                   # AI 指南文档
├── JUnit_Mockito/             # JUnit & Mockito 学习笔记
└── Notes/                     # 其他学习笔记
```

## 📱 Demo01: 车载蓝牙电话状态机

### 功能特性

| 功能 | 说明 |
|------|------|
| 蓝牙连接/断开 | 模拟蓝牙连接和断开 |
| 来电处理 | 模拟来电、接听、拒接 |
| 拨号功能 | 输入号码拨出电话 |
| 通话控制 | 挂断、保持、恢复通话 |
| 状态管理 | 完整的五状态通话状态机 |

### 技术栈

- **架构**: MVVM + 三层分离
- **Jetpack**: Lifecycle + ViewModel + LiveData
- **测试**: JUnit5 + Mockito
- **UI**: 原生 Android View (XML)
- **语言**: Java

### 架构设计

```
┌─────────────────────────────────────────────────────────┐
│  UI 层 (MainActivity)                                    │
├─────────────────────────────────────────────────────────┤
│  业务决策层 (BluetoothPhoneViewModel + 通话状态机)       │
├─────────────────────────────────────────────────────────┤
│  适配层 (IHfpClient 接口 + FakeHfpClient 实现)          │
└─────────────────────────────────────────────────────────┘
```

## 🧪 单元测试

### 测试目标

- **主要测试对象**: `BluetoothPhoneViewModel`
- **覆盖率目标**: 80%
- **Mock 对象**: `IHfpClient` (使用 Mockito)

### 运行测试

```bash
cd projects/demo01_bt_jetpack

# 运行单元测试
./gradlew test

# 生成测试报告
./gradlew testDebugUnitTest
```

### 测试依赖

```groovy
// JUnit5
testImplementation 'org.junit.jupiter:junit-jupiter-api:5.10.2'
testRuntimeOnly 'org.junit.jupiter:junit-jupiter-engine:5.10.2'

// Mockito
testImplementation 'org.mockito:mockito-core:5.11.0'
testImplementation 'org.mockito:mockito-junit-jupiter:5.11.0'

// LiveData 测试支持
testImplementation 'androidx.arch.core:core-testing:2.2.0'
```
# 许可证
本项目仅供个人学习使用。
