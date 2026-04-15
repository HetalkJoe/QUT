package com.example.btphone.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;

import com.example.btphone.R;
import com.example.btphone.client.FakeHfpClient;
import com.example.btphone.model.CallState;
import com.example.btphone.viewmodel.BluetoothPhoneViewModel;

import java.util.concurrent.Executor;

/**
 * 主界面 Activity —— 观察 ViewModel 的 LiveData 并展示状态，转发用户操作
 * <p>
 * 这个类是 UI 层，职责是：
 * 1. 观察 ViewModel 的 LiveData，根据状态更新界面元素
 * 2. 将用户的按钮点击转发给 ViewModel 或 FakeHfpClient
 * 3. 绑定 Lifecycle 事件到 ViewModel 的 start/stop
 * <p>
 * 不包含任何业务逻辑——所有决策（状态转移、校验、异常处理）都在 ViewModel 中完成。
 */
public class MainActivity extends AppCompatActivity {

    private BluetoothPhoneViewModel viewModel;
    private FakeHfpClient fakeHfpClient;

    // 状态展示区
    private TextView tvConnectionStatus;
    private TextView tvDeviceName;
    private TextView tvCallState;
    private TextView tvPhoneNumber;

    // 操作按钮
    private Button btnAccept;
    private Button btnReject;
    private Button btnHangup;
    private Button btnHold;
    private Button btnResume;

    // 模拟控制区
    private EditText etIncomingNumber;
    private EditText etDialNumber;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        initViewModel();
        observeLiveData();
        bindClickListeners();
        bindLifecycle();
    }

    private void initViews() {
        tvConnectionStatus = findViewById(R.id.tv_connection_status);
        tvDeviceName = findViewById(R.id.tv_device_name);
        tvCallState = findViewById(R.id.tv_call_state);
        tvPhoneNumber = findViewById(R.id.tv_phone_number);

        btnAccept = findViewById(R.id.btn_accept);
        btnReject = findViewById(R.id.btn_reject);
        btnHangup = findViewById(R.id.btn_hangup);
        btnHold = findViewById(R.id.btn_hold);
        btnResume = findViewById(R.id.btn_resume);

        etIncomingNumber = findViewById(R.id.et_incoming_number);
        etDialNumber = findViewById(R.id.et_dial_number);
    }

    private void initViewModel() {
        fakeHfpClient = new FakeHfpClient();
        // 生产环境中 Executor 应使用主线程 Handler，Demo 中直接用主线程执行即可
        Executor mainExecutor = Runnable::run;
        viewModel = new BluetoothPhoneViewModel(fakeHfpClient, mainExecutor);
    }

    /**
     * 观察 ViewModel 的所有 LiveData —— UI 层的核心职责
     * <p>
     * LiveData 的观察模式确保了：
     * 1. 只在 Activity 处于活跃状态时才接收更新（防止内存泄漏）
     * 2. 配置变更（如屏幕旋转）后自动收到最新数据（无需手动恢复）
     * 3. UI 更新总是在主线程执行（LiveData 的 observe 保证）
     */
    private void observeLiveData() {
        // 观察连接状态
        viewModel.getConnected().observe(this, connected -> {
            if (Boolean.TRUE.equals(connected)) {
                tvConnectionStatus.setText(R.string.connection_connected);
                tvConnectionStatus.setTextColor(ContextCompat.getColor(this, R.color.connected));
            } else {
                tvConnectionStatus.setText(R.string.connection_disconnected);
                tvConnectionStatus.setTextColor(ContextCompat.getColor(this, R.color.disconnected));
            }
        });

        // 观察设备名
        viewModel.getDeviceName().observe(this, name -> {
            if (name != null && !name.isEmpty()) {
                tvDeviceName.setText(getString(R.string.device_name_label, name));
            } else {
                tvDeviceName.setText(R.string.device_name_none);
            }
        });

        // 观察通话状态 —— 同时更新状态文字、颜色和操作按钮可见性
        viewModel.getCallState().observe(this, this::updateCallStateUI);

        // 观察通话号码
        viewModel.getPhoneNumber().observe(this, number -> {
            if (number != null && !number.isEmpty()) {
                tvPhoneNumber.setText(getString(R.string.phone_number_label, number));
            } else {
                tvPhoneNumber.setText("");
            }
        });

        // 观察错误提示 —— 统一用 Toast 展示
        viewModel.getErrorMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * 根据通话状态更新 UI —— 状态文字、颜色、操作按钮可见性
     * <p>
     * 操作按钮的显示/隐藏逻辑：
     * - IDLE：隐藏所有操作按钮（没有进行中的通话可操作）
     * - INCOMING：显示接听和拒接按钮
     * - OUTGOING：显示挂断按钮（取消拨号）
     * - ACTIVE：显示挂断和保持按钮
     * - HELD：显示挂断和恢复按钮
     */
    private void updateCallStateUI(CallState state) {
        if (state == null) return;

        tvCallState.setText(state.getDisplayText());

        // 根据状态设置颜色
        int colorResId;
        switch (state) {
            case INCOMING:
                colorResId = R.color.state_incoming;
                break;
            case OUTGOING:
                colorResId = R.color.state_outgoing;
                break;
            case ACTIVE:
                colorResId = R.color.state_active;
                break;
            case HELD:
                colorResId = R.color.state_held;
                break;
            default:
                colorResId = R.color.state_idle;
                break;
        }
        tvCallState.setTextColor(ContextCompat.getColor(this, colorResId));

        // 先隐藏所有操作按钮，再根据状态显示需要的按钮
        btnAccept.setVisibility(View.GONE);
        btnReject.setVisibility(View.GONE);
        btnHangup.setVisibility(View.GONE);
        btnHold.setVisibility(View.GONE);
        btnResume.setVisibility(View.GONE);

        switch (state) {
            case INCOMING:
                btnAccept.setVisibility(View.VISIBLE);
                btnReject.setVisibility(View.VISIBLE);
                break;
            case OUTGOING:
                btnHangup.setVisibility(View.VISIBLE);
                break;
            case ACTIVE:
                btnHangup.setVisibility(View.VISIBLE);
                btnHold.setVisibility(View.VISIBLE);
                break;
            case HELD:
                btnHangup.setVisibility(View.VISIBLE);
                btnResume.setVisibility(View.VISIBLE);
                break;
            default:
                break;
        }
    }

    private void bindClickListeners() {
        // ===== 操作按钮 =====
        btnAccept.setOnClickListener(v -> viewModel.acceptCall());
        btnReject.setOnClickListener(v -> viewModel.rejectCall());
        btnHangup.setOnClickListener(v -> viewModel.hangupCall());

        // 保持和恢复：由于 IHfpClient 接口没有 hold/resume 方法（真实 HFP 通过 AT 命令实现），
        // Demo 中直接通过 FakeHfpClient 的模拟方法触发回调
        btnHold.setOnClickListener(v -> {
            viewModel.holdCall();
            fakeHfpClient.simulateHold();
        });
        btnResume.setOnClickListener(v -> {
            viewModel.resumeCall();
            fakeHfpClient.simulateResume();
        });

        // ===== 模拟控制区 =====

        // 模拟蓝牙连接
        findViewById(R.id.btn_simulate_connect).setOnClickListener(v ->
                fakeHfpClient.simulateConnect("CarBT-Device"));

        // 模拟蓝牙断开
        findViewById(R.id.btn_simulate_disconnect).setOnClickListener(v ->
                fakeHfpClient.simulateDisconnect());

        // 模拟来电
        findViewById(R.id.btn_simulate_incoming).setOnClickListener(v -> {
            String number = etIncomingNumber.getText().toString().trim();
            if (number.isEmpty()) {
                Toast.makeText(this, R.string.error_empty_number, Toast.LENGTH_SHORT).show();
                return;
            }
            fakeHfpClient.simulateIncomingCall(number);
        });

        // 拨号
        findViewById(R.id.btn_dial).setOnClickListener(v -> {
            String number = etDialNumber.getText().toString().trim();
            viewModel.dial(number);
        });

        // 模拟对方接听
        findViewById(R.id.btn_simulate_remote_answer).setOnClickListener(v ->
                fakeHfpClient.simulateRemoteAnswer());
    }

    /**
     * 绑定 Activity 生命周期到 ViewModel 的 start/stop
     * <p>
     * 使用 LifecycleEventObserver 而非手动在 onStart/onStop 中调用，
     * 这样即使 Activity 代码变更，生命周期绑定也不会遗漏。
     * 这是 Jetpack Lifecycle 组件的标准用法。
     */
    private void bindLifecycle() {
        getLifecycle().addObserver((LifecycleEventObserver) (source, event) -> {
            if (event == Lifecycle.Event.ON_START) {
                viewModel.start();
            } else if (event == Lifecycle.Event.ON_STOP) {
                viewModel.stop();
            }
        });
    }
}
