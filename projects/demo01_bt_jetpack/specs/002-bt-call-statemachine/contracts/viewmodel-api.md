# Contract: BluetoothPhoneViewModel Public API

ViewModel 对外暴露的方法和 LiveData 字段，是 UI 层与业务层之间的契约。

## 构造函数

### `BluetoothPhoneViewModel(IHfpClient hfpClient, Executor executor)`
- **参数**:
  - `hfpClient` — 蓝牙 HFP 能力接口（非 null）
  - `executor` — 回调处理线程执行器（非 null），生产用线程池，测试用 `Runnable::run`

## LiveData 字段（只读）

| 字段 | 类型 | 初始值 | 说明 |
|------|------|--------|------|
| callState | LiveData\<CallState\> | IDLE | 当前通话状态 |
| connected | LiveData\<Boolean\> | false | 蓝牙连接状态 |
| deviceName | LiveData\<String\> | "" 或 null | 已连接设备名 |
| phoneNumber | LiveData\<String\> | "" 或 null | 当前通话号码 |

## 生命周期方法

### `void start()`
- **语义**: 启动 ViewModel，注册蓝牙回调
- **幂等性**: 已启动时忽略重复调用
- **调用时机**: Activity ON_START

### `void stop()`
- **语义**: 停止 ViewModel，解绑回调，状态重置为 IDLE
- **幂等性**: 已停止时忽略重复调用
- **调用时机**: Activity ON_STOP

## 用户操作方法

### `void dial(String number)`
- **前置条件**: 蓝牙已连接 + 当前状态为 IDLE + 号码非空非 null
- **成功行为**: 状态 IDLE → OUTGOING，phoneNumber 更新
- **失败行为**: 保持 IDLE，向 UI 暴露错误提示信息

### `void acceptCall()`
- **前置条件**: 当前状态为 INCOMING
- **成功行为**: 状态 INCOMING → ACTIVE

### `void rejectCall()`
- **前置条件**: 当前状态为 INCOMING
- **成功行为**: 状态 INCOMING → IDLE，phoneNumber 清空

### `void hangupCall()`
- **前置条件**: 当前状态为 ACTIVE 或 HELD
- **成功行为**: 状态 → IDLE，phoneNumber 清空

### `void holdCall()`
- **前置条件**: 当前状态为 ACTIVE
- **成功行为**: 状态 ACTIVE → HELD

### `void resumeCall()`
- **前置条件**: 当前状态为 HELD
- **成功行为**: 状态 HELD → ACTIVE
