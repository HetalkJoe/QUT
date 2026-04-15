# Interface Contract: IHfpClient

蓝牙 HFP（Hands-Free Profile）能力封装接口。业务层通过此接口与蓝牙底层交互，是单元测试的核心 Mock 边界。

## 方法签名

### `boolean isConnected()`
- **语义**: 查询当前蓝牙 HFP 是否已连接
- **返回值**: `true` 已连接，`false` 未连接
- **副作用**: 无
- **线程安全**: 可从任意线程调用

### `void registerCallback(HfpCallback callback)`
- **语义**: 注册蓝牙事件回调
- **参数**: `callback` — 非 null 的 HfpCallback 实现
- **前置条件**: callback 不为 null
- **幂等性**: 重复注册同一 callback 不产生多次回调
- **调用时机**: ViewModel.start() 时调用

### `void unregisterCallback(HfpCallback callback)`
- **语义**: 解绑蓝牙事件回调
- **参数**: `callback` — 之前注册过的 HfpCallback
- **幂等性**: 解绑未注册的 callback 不报错
- **调用时机**: ViewModel.stop() 时调用

### `boolean dial(String number)`
- **语义**: 发起蓝牙电话拨号
- **参数**: `number` — 非 null、非空的电话号码
- **返回值**: `true` 拨号请求已发送，`false` 拨号失败（如未连接）
- **前置条件**: 蓝牙已连接，号码非空非 null
- **副作用**: 成功时触发 HfpCallback.onCallStateChanged(OUTGOING, number)

### `boolean acceptCall()`
- **语义**: 接听当前来电
- **返回值**: `true` 接听成功，`false` 失败（如无来电）
- **前置条件**: 当前有来电（INCOMING 状态）
- **副作用**: 成功时触发 HfpCallback.onCallStateChanged(ACTIVE, number)

### `boolean rejectCall()`
- **语义**: 拒接当前来电
- **返回值**: `true` 拒接成功，`false` 失败
- **前置条件**: 当前有来电（INCOMING 状态）
- **副作用**: 成功时触发 HfpCallback.onCallStateChanged(IDLE, null)

### `boolean hangupCall()`
- **语义**: 挂断当前通话
- **返回值**: `true` 挂断成功，`false` 失败
- **前置条件**: 当前在通话中（ACTIVE 或 HELD 状态）
- **副作用**: 成功时触发 HfpCallback.onCallStateChanged(IDLE, null)
