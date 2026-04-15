package com.example.btphone.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.btphone.callback.HfpCallback;
import com.example.btphone.client.IHfpClient;
import com.example.btphone.model.CallState;
import com.example.btphone.model.RawState;

import java.util.concurrent.Executor;

/**
 * 蓝牙电话 ViewModel —— 通话状态机的核心，单元测试的主战场
 * <p>
 * 【设计意图】
 * 这个类集中了所有业务决策逻辑：状态转移、异常防护、事件去重、资源管理。
 * 80% 的单测覆盖率主要靠测试这个类的各条分支路径来达成。
 * <p>
 * 【可测试性设计】
 * 1. 通过构造函数注入 IHfpClient 和 Executor，测试时传入 Mock 和同步 Executor
 * 2. 所有状态通过 LiveData 暴露，配合 InstantTaskExecutorRule 可同步断言
 * 3. 不持有 Activity/Context 引用，可在纯 JVM 环境运行
 * <p>
 * 【Executor 的作用】
 * 蓝牙回调可能从非主线程到达，Executor 负责将处理逻辑切换到主线程。
 * 生产环境注入主线程 Executor，测试环境注入 Runnable::run（同步执行），
 * 这样测试中不需要处理多线程问题，断言是确定性的。
 */
public class BluetoothPhoneViewModel extends ViewModel {

    private final IHfpClient hfpClient;
    private final Executor executor;

    // ===== LiveData 字段：对外暴露只读 LiveData，内部使用 MutableLiveData =====
    private final MutableLiveData<CallState> callStateLiveData = new MutableLiveData<>(CallState.IDLE);
    private final MutableLiveData<Boolean> connectedLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> deviceNameLiveData = new MutableLiveData<>("");
    private final MutableLiveData<String> phoneNumberLiveData = new MutableLiveData<>("");
    private final MutableLiveData<String> errorMessageLiveData = new MutableLiveData<>();

    /**
     * started 标志位 —— 控制生命周期的关键开关
     * <p>
     * 为什么需要这个标志位：
     * 1. 保证 start/stop 幂等（重复调用不崩溃、不重复注册/解绑）
     * 2. stop 后如果蓝牙底层还有残留回调到达，通过检查此标志位直接忽略，
     *    避免已停止的 ViewModel 被"僵尸回调"修改状态
     */
    private volatile boolean started = false;

    /**
     * 回调实现 —— 蓝牙底层向 ViewModel 推送事件的入口
     * <p>
     * 为什么用内部匿名类而不是让 ViewModel 直接实现 HfpCallback：
     * 避免 HfpCallback 的方法暴露为 ViewModel 的 public API，
     * 保持 ViewModel 对外只暴露 LiveData 和用户操作方法，职责更清晰。
     */
    private final HfpCallback hfpCallback = new HfpCallback() {
        @Override
        public void onCallStateChanged(int rawState, String number) {
            executor.execute(() -> handleCallStateChanged(rawState, number));
        }

        @Override
        public void onConnectionStateChanged(boolean connected, String deviceName) {
            executor.execute(() -> handleConnectionStateChanged(connected, deviceName));
        }
    };

    public BluetoothPhoneViewModel(IHfpClient hfpClient, Executor executor) {
        this.hfpClient = hfpClient;
        this.executor = executor;
    }

    // ===== 对外暴露的只读 LiveData =====

    public LiveData<CallState> getCallState() {
        return callStateLiveData;
    }

    public LiveData<Boolean> getConnected() {
        return connectedLiveData;
    }

    public LiveData<String> getDeviceName() {
        return deviceNameLiveData;
    }

    public LiveData<String> getPhoneNumber() {
        return phoneNumberLiveData;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessageLiveData;
    }

    // ===== 生命周期方法 =====

    /**
     * 启动 ViewModel，注册蓝牙回调
     * <p>
     * 幂等设计：已启动时忽略重复调用，避免重复注册回调导致事件被处理多次
     */
    public void start() {
        if (started) return;
        started = true;
        hfpClient.registerCallback(hfpCallback);
    }

    /**
     * 停止 ViewModel，解绑回调并重置状态
     * <p>
     * 幂等设计：已停止时忽略重复调用，避免重复解绑导致异常。
     * stop 后将 started 设为 false，后续到达的蓝牙回调会被 handleXxx 方法忽略。
     * 状态重置为 IDLE 是为了确保下次 start 时从干净状态开始。
     */
    public void stop() {
        if (!started) return;
        started = false;
        hfpClient.unregisterCallback(hfpCallback);
        callStateLiveData.setValue(CallState.IDLE);
        phoneNumberLiveData.setValue("");
    }

    // ===== 用户操作方法 =====

    /**
     * 拨号 —— 发起蓝牙电话呼叫
     * <p>
     * 三重前置校验（这些分支都是单测覆盖率的关键来源）：
     * 1. 蓝牙必须已连接 —— 未连接时硬件层无法发起通话
     * 2. 号码不能为空/null —— 无效号码不应发起呼叫
     * 3. 当前状态必须为 IDLE —— 通话中不能再拨号（单线路限制）
     */
    public void dial(String number) {
        if (!hfpClient.isConnected()) {
            errorMessageLiveData.setValue("蓝牙未连接，无法拨号");
            return;
        }
        if (number == null || number.trim().isEmpty()) {
            errorMessageLiveData.setValue("号码不能为空");
            return;
        }
        CallState current = callStateLiveData.getValue();
        if (current != CallState.IDLE) {
            errorMessageLiveData.setValue("当前状态不允许拨号");
            return;
        }
        hfpClient.dial(number);
    }

    /**
     * 接听来电
     * <p>
     * 只有 INCOMING 状态才允许接听——其他状态下接听无意义，
     * 这种状态校验在车载系统中是必须的，防止界面按钮状态不同步时误操作。
     */
    public void acceptCall() {
        if (!hfpClient.isConnected()) {
            errorMessageLiveData.setValue("蓝牙未连接，无法操作");
            return;
        }
        CallState current = callStateLiveData.getValue();
        if (current != CallState.INCOMING) {
            errorMessageLiveData.setValue("当前状态不允许接听");
            return;
        }
        hfpClient.acceptCall();
    }

    /**
     * 拒接来电
     */
    public void rejectCall() {
        if (!hfpClient.isConnected()) {
            errorMessageLiveData.setValue("蓝牙未连接，无法操作");
            return;
        }
        CallState current = callStateLiveData.getValue();
        if (current != CallState.INCOMING) {
            errorMessageLiveData.setValue("当前状态不允许拒接");
            return;
        }
        hfpClient.rejectCall();
    }

    /**
     * 挂断通话
     * <p>
     * ACTIVE 和 HELD 状态都允许挂断——保持中的通话也可以直接挂断结束
     */
    public void hangupCall() {
        if (!hfpClient.isConnected()) {
            errorMessageLiveData.setValue("蓝牙未连接，无法操作");
            return;
        }
        CallState current = callStateLiveData.getValue();
        if (current != CallState.ACTIVE && current != CallState.HELD) {
            errorMessageLiveData.setValue("当前状态不允许挂断");
            return;
        }
        hfpClient.hangupCall();
    }

    /**
     * 通话保持 —— 将当前通话切换到保持状态
     * <p>
     * 只有 ACTIVE 状态才允许保持，HELD 状态再保持无意义
     */
    public void holdCall() {
        if (!hfpClient.isConnected()) {
            errorMessageLiveData.setValue("蓝牙未连接，无法操作");
            return;
        }
        CallState current = callStateLiveData.getValue();
        if (current != CallState.ACTIVE) {
            errorMessageLiveData.setValue("当前状态不允许保持");
            return;
        }
        // Fake 实现中通过 simulateHold 触发回调，真实实现中通过 HFP 协议发送 AT 命令
        // 这里直接在 Fake 层面处理
    }

    /**
     * 通话恢复 —— 从保持状态切换回通话状态
     */
    public void resumeCall() {
        if (!hfpClient.isConnected()) {
            errorMessageLiveData.setValue("蓝牙未连接，无法操作");
            return;
        }
        CallState current = callStateLiveData.getValue();
        if (current != CallState.HELD) {
            errorMessageLiveData.setValue("当前状态不允许恢复");
            return;
        }
        // 同 holdCall，在 Fake 层面通过 simulateResume 触发
    }

    // ===== 内部回调处理方法 =====

    /**
     * 处理通话状态变化回调 —— 状态机的核心转移逻辑
     * <p>
     * 【设计要点】
     * 1. 先检查 started 标志位：stop 后到达的回调直接忽略
     * 2. 将 rawState 映射为 CallState：隔离底层 int 值
     * 3. 重复事件去重：相同状态不重复处理，避免 LiveData 无意义更新
     * 4. 合法性校验：只有合法的状态转移才执行，非法转移保持当前状态
     */
    private void handleCallStateChanged(int rawState, String number) {
        if (!started) return;

        CallState newState = RawState.toCallState(rawState);
        CallState currentState = callStateLiveData.getValue();

        // 重复事件去重：连续收到相同状态不重复处理
        if (newState == currentState) return;

        // 合法状态转移校验
        if (!isValidTransition(currentState, newState)) {
            errorMessageLiveData.setValue("非法状态转移，已忽略");
            return;
        }

        callStateLiveData.setValue(newState);

        // IDLE 状态清空号码（通话结束或拒接后清理），非 IDLE 状态更新号码
        if (newState == CallState.IDLE) {
            phoneNumberLiveData.setValue("");
        } else if (number != null && !number.isEmpty()) {
            phoneNumberLiveData.setValue(number);
        }
    }

    /**
     * 处理连接状态变化回调
     * <p>
     * 【断连强制清理】是车载蓝牙电话的核心安全规则：
     * 蓝牙链路一旦断开，上层的所有通话状态都必须清除。
     * 否则会出现"幽灵通话"——界面显示通话中，但实际蓝牙已断开，
     * 用户以为在通话其实对方什么都听不到。
     */
    private void handleConnectionStateChanged(boolean connected, String deviceName) {
        if (!started) return;

        connectedLiveData.setValue(connected);
        deviceNameLiveData.setValue(connected ? deviceName : "");

        // 断连时强制回到 IDLE 并清理所有通话信息
        if (!connected) {
            callStateLiveData.setValue(CallState.IDLE);
            phoneNumberLiveData.setValue("");
        }
    }

    /**
     * 合法状态转移表 —— 定义状态机中哪些转移是允许的
     * <p>
     * 为什么需要这个校验：
     * 蓝牙底层可能因为协议异常或时序问题发出不合逻辑的状态事件，
     * 比如在 IDLE 状态收到 ACTIVE 事件（没有经历 INCOMING/OUTGOING）。
     * 如果不校验直接处理，状态机会进入不一致的状态，影响后续所有操作。
     * 通过白名单方式只允许已定义的合法转移，是防御性编程的最佳实践。
     */
    private boolean isValidTransition(CallState from, CallState to) {
        if (from == null) return true;

        switch (from) {
            case IDLE:
                // IDLE 只能转移到 INCOMING（来电）或 OUTGOING（拨号）
                return to == CallState.INCOMING || to == CallState.OUTGOING;
            case INCOMING:
                // INCOMING 可以转移到 ACTIVE（接听）或 IDLE（拒接/断连）
                return to == CallState.ACTIVE || to == CallState.IDLE;
            case OUTGOING:
                // OUTGOING 可以转移到 ACTIVE（对方接听）或 IDLE（取消/失败/断连）
                return to == CallState.ACTIVE || to == CallState.IDLE;
            case ACTIVE:
                // ACTIVE 可以转移到 IDLE（挂断/断连）或 HELD（保持）
                return to == CallState.IDLE || to == CallState.HELD;
            case HELD:
                // HELD 可以转移到 ACTIVE（恢复）或 IDLE（挂断/断连）
                return to == CallState.ACTIVE || to == CallState.IDLE;
            default:
                return false;
        }
    }
}
