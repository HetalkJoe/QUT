# Interface Contract: HfpCallback

蓝牙 HFP 事件回调接口。蓝牙底层通过此接口向上层（ViewModel）推送状态变化事件。

## 方法签名

### `void onCallStateChanged(int rawState, String number)`
- **语义**: 通话状态发生变化时被调用
- **参数**:
  - `rawState` — 原始状态 int 值，对应 RawState 常量（0=IDLE, 1=INCOMING, 2=OUTGOING, 3=ACTIVE, 4=HELD）
  - `number` — 关联的电话号码（来电号码或拨出号码），IDLE 时可为 null
- **调用线程**: 可能从非主线程调用，ViewModel 需通过 Executor 切换到主线程处理
- **调用频率**: 每次底层状态变化调用一次，可能出现重复事件

### `void onConnectionStateChanged(boolean connected, String deviceName)`
- **语义**: 蓝牙 HFP 连接状态变化时被调用
- **参数**:
  - `connected` — `true` 已连接，`false` 已断开
  - `deviceName` — 设备名称（断开时可为 null 或空字符串）
- **调用线程**: 可能从非主线程调用
- **关键行为**: 当 `connected=false` 时，ViewModel 必须强制回到 IDLE 状态并释放所有通话资源
