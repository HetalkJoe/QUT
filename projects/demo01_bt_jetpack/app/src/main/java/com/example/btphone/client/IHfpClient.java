package com.example.btphone.client;

import com.example.btphone.callback.HfpCallback;

/**
 * 蓝牙 HFP 能力封装接口 —— 业务层与蓝牙底层之间的隔离边界
 * <p>
 * 这是整个可测试性设计的关键：ViewModel 只依赖这个接口，不依赖任何蓝牙 SDK 具体类。
 * 运行 demo 时注入 FakeHfpClient，单元测试时注入 Mockito Mock。
 * 未来对接真实蓝牙时，只需新增一个真实实现类，业务层代码无需改动。
 */
public interface IHfpClient {

    /**
     * 查询当前蓝牙 HFP 是否已连接
     */
    boolean isConnected();

    /**
     * 注册蓝牙事件回调。重复注册同一 callback 不产生多次回调。
     */
    void registerCallback(HfpCallback callback);

    /**
     * 解绑蓝牙事件回调。解绑未注册的 callback 不报错。
     */
    void unregisterCallback(HfpCallback callback);

    /**
     * 发起蓝牙电话拨号
     *
     * @param number 非 null、非空的电话号码
     * @return true 表示拨号请求已发送，false 表示拨号失败
     */
    boolean dial(String number);

    /**
     * 接听当前来电
     *
     * @return true 接听成功，false 失败（如无来电）
     */
    boolean acceptCall();

    /**
     * 拒接当前来电
     *
     * @return true 拒接成功，false 失败
     */
    boolean rejectCall();

    /**
     * 挂断当前通话
     *
     * @return true 挂断成功，false 失败
     */
    boolean hangupCall();
}
