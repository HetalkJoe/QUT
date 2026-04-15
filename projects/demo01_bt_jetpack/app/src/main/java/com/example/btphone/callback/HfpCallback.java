package com.example.btphone.callback;

/**
 * 蓝牙 HFP 事件回调接口 —— 底层向上层推送状态变化的通道
 * <p>
 * 在真实车载系统中，蓝牙协议栈通过回调通知应用层状态变化。
 * 这里将回调抽象为接口，使 ViewModel 不直接依赖蓝牙 SDK，
 * 单元测试时可以精确控制回调时机和参数。
 */
public interface HfpCallback {

    /**
     * 通话状态变化时被调用
     *
     * @param rawState 原始状态 int 值，对应 RawState 中的常量（0~4）
     * @param number   关联的电话号码（来电或拨出号码），IDLE 时可为 null
     */
    void onCallStateChanged(int rawState, String number);

    /**
     * 蓝牙 HFP 连接状态变化时被调用
     *
     * @param connected  true 表示已连接，false 表示已断开
     * @param deviceName 设备名称，断开时可为 null 或空字符串
     */
    void onConnectionStateChanged(boolean connected, String deviceName);
}
