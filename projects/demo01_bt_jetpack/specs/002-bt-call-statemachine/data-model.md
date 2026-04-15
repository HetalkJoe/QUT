# Data Model: 车载蓝牙电话通话状态机 Demo

**Branch**: `002-bt-call-statemachine` | **Date**: 2026-04-03

## 实体定义

### 1. CallState（通话状态枚举）

表示通话状态机的当前阶段。

| 值 | 说明 | 对应 UI 文本 |
|------|------|-------------|
| IDLE | 空闲，无通话 | "空闲" |
| INCOMING | 有来电，振铃中 | "来电中" |
| OUTGOING | 正在拨出，等待对方接听 | "拨号中" |
| ACTIVE | 通话中 | "通话中" |
| HELD | 通话保持 | "保持中" |

**初始值**: IDLE

### 2. RawState（底层原始状态常量）

蓝牙 HFP 回调中传入的原始状态 int 值，用于 ViewModel 将底层事件映射到 CallState。

| 常量名 | 值 | 对应 CallState |
|--------|------|--------------|
| CALL_STATE_IDLE | 0 | IDLE |
| CALL_STATE_INCOMING | 1 | INCOMING |
| CALL_STATE_OUTGOING | 2 | OUTGOING |
| CALL_STATE_ACTIVE | 3 | ACTIVE |
| CALL_STATE_HELD | 4 | HELD |

### 3. ConnectionInfo（连接信息）

通过 ViewModel 中的 LiveData 暴露给 UI，无需独立实体类。

| 属性 | 类型 | 说明 |
|------|------|------|
| connected | boolean | 蓝牙是否已连接 |
| deviceName | String | 已连接设备名称（未连接时为 null 或空字符串） |

**通过 LiveData 暴露方式**：
- `LiveData<Boolean>` — 连接状态
- `LiveData<String>` — 设备名称

### 4. BluetoothPhoneViewModel 暴露的 LiveData 字段

| LiveData | 类型 | 说明 |
|----------|------|------|
| callState | LiveData\<CallState\> | 当前通话状态 |
| connected | LiveData\<Boolean\> | 蓝牙连接状态 |
| deviceName | LiveData\<String\> | 已连接设备名 |
| phoneNumber | LiveData\<String\> | 当前通话号码 |

## 状态转移图

```
                    收到来电事件
            ┌──────────────────────┐
            │                      ▼
          IDLE ──── 用户拨号 ──→ OUTGOING
            ▲                      │
            │                      │ 对方接听
     用户拒接│                      ▼
     蓝牙断连│    INCOMING ──→  ACTIVE ←──→ HELD
            │     用户接听        │           │
            │                     │ 挂断      │ 蓝牙断连
            └─────────────────────┘           │
            ▲                                 │
            └─────────────────────────────────┘

  ★ 任何状态 → IDLE：蓝牙断连时强制回到 IDLE 并释放所有资源
```

## 合法状态转移表

| 当前状态 | 事件/动作 | 目标状态 | 前置条件 |
|---------|----------|---------|---------|
| IDLE | 收到来电事件 | INCOMING | 蓝牙已连接 |
| IDLE | 用户拨号 | OUTGOING | 蓝牙已连接 + 号码非空非null |
| INCOMING | 用户接听 | ACTIVE | — |
| INCOMING | 用户拒接 | IDLE | — |
| INCOMING | 蓝牙断连 | IDLE | — |
| OUTGOING | 对方接听 | ACTIVE | — |
| OUTGOING | 用户取消 | IDLE | — |
| OUTGOING | 蓝牙断连 | IDLE | — |
| ACTIVE | 用户挂断 | IDLE | — |
| ACTIVE | 用户保持 | HELD | — |
| ACTIVE | 蓝牙断连 | IDLE | — |
| HELD | 用户恢复 | ACTIVE | — |
| HELD | 蓝牙断连 | IDLE | — |

## 非法状态转移处理规则

| 场景 | 处理方式 |
|------|---------|
| 重复收到相同状态事件 | 忽略（去重），不触发任何状态变更 |
| 在不允许的状态下收到操作 | 保持当前状态，向用户显示简短提示 |
| stop 后收到蓝牙回调 | 忽略，不改变任何状态 |
| 蓝牙未连接时用户尝试操作 | 拒绝操作，向用户显示简短提示 |

## 实体关系

```
IHfpClient ──(注入)──→ BluetoothPhoneViewModel ──(LiveData)──→ MainActivity
     │                        │
     │                        ├── callState: LiveData<CallState>
     │                        ├── connected: LiveData<Boolean>
     │                        ├── deviceName: LiveData<String>
     │                        └── phoneNumber: LiveData<String>
     │
     └── HfpCallback ──(回调)──→ BluetoothPhoneViewModel.onCallStateChanged()
                                 BluetoothPhoneViewModel.onConnectionStateChanged()
```

## 验证规则

| 规则 | 适用场景 |
|------|---------|
| 号码不能为 null 或空字符串 | dial() 操作前校验 |
| 蓝牙必须已连接 | 拨号、来电相关操作前校验 |
| start/stop 幂等 | 重复调用不产生副作用 |
| 状态转移必须合法 | 参照合法状态转移表 |
