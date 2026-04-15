package com.example.btphone.model;

/**
 * 蓝牙 HFP 原始状态常量 —— 模拟底层蓝牙协议栈回传的 int 值
 * <p>
 * 车载蓝牙电话中，底层 HFP 回调通常以 int 形式传递通话状态。
 * 这里用常量类封装这些值，并提供到 CallState 的映射方法，
 * 使得 ViewModel 不需要直接处理原始 int，降低耦合。
 */
public final class RawState {

    public static final int CALL_STATE_IDLE = 0;
    public static final int CALL_STATE_INCOMING = 1;
    public static final int CALL_STATE_OUTGOING = 2;
    public static final int CALL_STATE_ACTIVE = 3;
    public static final int CALL_STATE_HELD = 4;

    private RawState() {
        // 工具类，禁止实例化
    }

    /**
     * 将底层原始 int 状态值映射为类型安全的 CallState 枚举。
     * 未知状态默认映射为 IDLE，这是一种防御性编程策略——
     * 即使底层传来异常值，状态机也不会进入未定义状态。
     */
    public static CallState toCallState(int rawState) {
        switch (rawState) {
            case CALL_STATE_IDLE:
                return CallState.IDLE;
            case CALL_STATE_INCOMING:
                return CallState.INCOMING;
            case CALL_STATE_OUTGOING:
                return CallState.OUTGOING;
            case CALL_STATE_ACTIVE:
                return CallState.ACTIVE;
            case CALL_STATE_HELD:
                return CallState.HELD;
            default:
                // 防御性处理：未知的原始状态值回退到 IDLE，避免状态机进入未定义状态
                return CallState.IDLE;
        }
    }
}
