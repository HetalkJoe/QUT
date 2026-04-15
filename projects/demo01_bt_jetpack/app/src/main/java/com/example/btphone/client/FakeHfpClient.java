package com.example.btphone.client;

import com.example.btphone.callback.HfpCallback;
import com.example.btphone.model.RawState;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * IHfpClient 的 Fake 实现 —— 用于 Demo 运行时模拟蓝牙 HFP 交互
 * <p>
 * 【Fake vs Mock 的区别】
 * - Fake：拥有简化但完整的内部逻辑，可独立运行，适合做 Demo 演示
 * - Mock：由 Mockito 动态生成，只关心"方法是否被调用、参数是否正确"，适合单元测试
 * <p>
 * 这个 Fake 的价值在于：让 Demo 的 UI 能交互演示完整的蓝牙电话流程，
 * 而单元测试时完全不需要这个类，直接 Mock IHfpClient 接口即可。
 * <p>
 * 【线程安全说明】
 * 使用 CopyOnWriteArrayList 管理回调列表，因为注册/解绑和回调触发可能在不同线程。
 * 这是车载系统中常见的模式——蓝牙事件可能从任意线程回调。
 */
public class FakeHfpClient implements IHfpClient {

    private final List<HfpCallback> callbacks = new CopyOnWriteArrayList<>();
    private volatile boolean connected = false;
    private volatile String currentDeviceName = null;
    private volatile String currentNumber = null;
    private volatile boolean inCall = false;
    private volatile boolean held = false;

    @Override
    public boolean isConnected() {
        return connected;
    }

    @Override
    public void registerCallback(HfpCallback callback) {
        if (callback != null && !callbacks.contains(callback)) {
            callbacks.add(callback);
        }
    }

    @Override
    public void unregisterCallback(HfpCallback callback) {
        callbacks.remove(callback);
    }

    @Override
    public boolean dial(String number) {
        if (!connected || number == null || number.trim().isEmpty()) {
            return false;
        }
        currentNumber = number;
        inCall = true;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_OUTGOING, number);
        return true;
    }

    @Override
    public boolean acceptCall() {
        if (!connected || currentNumber == null) {
            return false;
        }
        inCall = true;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_ACTIVE, currentNumber);
        return true;
    }

    @Override
    public boolean rejectCall() {
        if (!connected || currentNumber == null) {
            return false;
        }
        String number = currentNumber;
        currentNumber = null;
        inCall = false;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_IDLE, null);
        return true;
    }

    @Override
    public boolean hangupCall() {
        if (!connected || !inCall) {
            return false;
        }
        currentNumber = null;
        inCall = false;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_IDLE, null);
        return true;
    }

    // ==================== 模拟控制方法（供 Demo UI 调用） ====================

    /**
     * 模拟蓝牙设备连接
     * <p>
     * 在真实车载系统中，这个事件由蓝牙协议栈在设备配对连接后触发。
     * Demo 中通过按钮手动触发，方便学习观察连接状态变化流程。
     */
    public void simulateConnect(String deviceName) {
        this.connected = true;
        this.currentDeviceName = deviceName;
        notifyConnectionStateChanged(true, deviceName);
    }

    /**
     * 模拟蓝牙设备断开
     * <p>
     * 断开时必须清理所有通话状态——这是车载蓝牙电话的核心安全规则：
     * 蓝牙链路断了，上层不应该还保留任何通话状态，否则会出现"幽灵通话"。
     */
    public void simulateDisconnect() {
        this.connected = false;
        this.currentDeviceName = null;
        this.currentNumber = null;
        this.inCall = false;
        this.held = false;
        notifyConnectionStateChanged(false, null);
    }

    /**
     * 模拟来电事件
     * <p>
     * 在真实系统中，这个事件由蓝牙 HFP 协议栈在手机收到来电时推送。
     * 来电号码由远端手机提供，可能为空（未知号码来电）。
     */
    public void simulateIncomingCall(String number) {
        if (!connected) return;
        currentNumber = number;
        inCall = false;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_INCOMING, number);
    }

    /**
     * 模拟对方接听（拨出后对方接听了电话）
     * <p>
     * 真实系统中，对方接听后 HFP 协议栈会回传 ACTIVE 状态。
     * Demo 中用按钮模拟这个远端事件。
     */
    public void simulateRemoteAnswer() {
        if (!connected || currentNumber == null) return;
        inCall = true;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_ACTIVE, currentNumber);
    }

    /**
     * 模拟通话保持
     */
    public void simulateHold() {
        if (!connected || !inCall) return;
        held = true;
        notifyCallStateChanged(RawState.CALL_STATE_HELD, currentNumber);
    }

    /**
     * 模拟通话恢复
     */
    public void simulateResume() {
        if (!connected || !inCall) return;
        held = false;
        notifyCallStateChanged(RawState.CALL_STATE_ACTIVE, currentNumber);
    }

    // ==================== 内部辅助方法 ====================

    private void notifyCallStateChanged(int rawState, String number) {
        for (HfpCallback callback : callbacks) {
            callback.onCallStateChanged(rawState, number);
        }
    }

    private void notifyConnectionStateChanged(boolean connected, String deviceName) {
        for (HfpCallback callback : callbacks) {
            callback.onConnectionStateChanged(connected, deviceName);
        }
    }
}
