package com.example.btphone.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

import com.example.btphone.callback.HfpCallback;
import com.example.btphone.client.IHfpClient;
import com.example.btphone.model.CallState;
import com.example.btphone.model.RawState;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class BluetoothPhoneViewModelTest {

    @Mock
    IHfpClient hfpClient;

    @Captor
    ArgumentCaptor<HfpCallback> callbackCaptor;

    BluetoothPhoneViewModel viewModel;

    @BeforeEach
    void setUp() {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override
            public void executeOnDiskIO(Runnable runnable) { runnable.run(); }
            @Override
            public void postToMainThread(Runnable runnable) { runnable.run(); }
            @Override
            public boolean isMainThread() { return true; }
        });
        viewModel = new BluetoothPhoneViewModel(hfpClient, Runnable::run);
    }

    @AfterEach
    void tearDown() {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }

    // ==================== 生命周期测试 ====================

    @Nested
    @DisplayName("生命周期：start / stop")
    class LifecycleTests {

        @Test
        @DisplayName("初始状态：IDLE、未连接、空号码、无错误")
        void initialState() {
            assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            assertEquals(false, viewModel.getConnected().getValue());
            assertEquals("", viewModel.getDeviceName().getValue());
            assertEquals("", viewModel.getPhoneNumber().getValue());
            assertNull(viewModel.getErrorMessage().getValue());
        }

        @Test
        @DisplayName("start 应注册回调")
        void start_registersCallback() {
            viewModel.start();
            Mockito.verify(hfpClient).registerCallback(callbackCaptor.capture());
        }

        @Test
        @DisplayName("重复 start 只注册一次回调（幂等）")
        void start_idempotent() {
            viewModel.start();
            viewModel.start();
            Mockito.verify(hfpClient, Mockito.times(1)).registerCallback(callbackCaptor.capture());
        }

        @Test
        @DisplayName("stop 应解绑回调并重置状态")
        void stop_unregistersAndResets() {
            viewModel.start();
            Mockito.verify(hfpClient).registerCallback(callbackCaptor.capture());
            HfpCallback cb = callbackCaptor.getValue();

            cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, "123");
            cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "123");
            assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());

            viewModel.stop();
            Mockito.verify(hfpClient).unregisterCallback(cb);
            assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            assertEquals("", viewModel.getPhoneNumber().getValue());
        }

        @Test
        @DisplayName("重复 stop 只解绑一次（幂等）")
        void stop_idempotent() {
            viewModel.start();
            Mockito.verify(hfpClient).registerCallback(callbackCaptor.capture());
            HfpCallback cb = callbackCaptor.getValue();

            viewModel.stop();
            viewModel.stop();
            Mockito.verify(hfpClient, Mockito.times(1)).unregisterCallback(cb);
        }

        @Test
        @DisplayName("stop 后回调被忽略（僵尸回调防护）")
        void stop_ignoresSubsequentCallbacks() {
            viewModel.start();
            Mockito.verify(hfpClient).registerCallback(callbackCaptor.capture());
            HfpCallback cb = callbackCaptor.getValue();

            viewModel.stop();
            cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, "456");
            assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            assertEquals("", viewModel.getPhoneNumber().getValue());
        }
    }

    // ==================== 已 start 场景下的所有测试 ====================

    @Nested
    @DisplayName("业务逻辑（已 start）")
    class AfterStartTests {

        private HfpCallback cb;

        @BeforeEach
        void startAndCapture() {
            viewModel.start();
            Mockito.verify(hfpClient).registerCallback(callbackCaptor.capture());
            cb = callbackCaptor.getValue();
        }

        // ---------- 状态驱动辅助方法（每次严格走合法路径） ----------

        private void driveToIncoming(String number) {
            cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, number);
        }

        private void driveToOutgoing(String number) {
            cb.onCallStateChanged(RawState.CALL_STATE_OUTGOING, number);
        }

        private void driveToActive(String number) {
            driveToIncoming(number);
            cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, number);
        }

        private void driveToHeld(String number) {
            driveToActive(number);
            cb.onCallStateChanged(RawState.CALL_STATE_HELD, number);
        }

        // ==================== 状态转移测试 ====================

        @Nested
        @DisplayName("状态转移")
        class StateTransitionTests {

            @Test
            @DisplayName("IDLE → INCOMING")
            void idle_to_incoming() {
                driveToIncoming("138");
                assertEquals(CallState.INCOMING, viewModel.getCallState().getValue());
                assertEquals("138", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("IDLE → OUTGOING")
            void idle_to_outgoing() {
                driveToOutgoing("139");
                assertEquals(CallState.OUTGOING, viewModel.getCallState().getValue());
                assertEquals("139", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("INCOMING → ACTIVE（接听）")
            void incoming_to_active() {
                driveToIncoming("138");
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("INCOMING → IDLE（拒接）")
            void incoming_to_idle() {
                driveToIncoming("138");
                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("OUTGOING → ACTIVE（对方接听）")
            void outgoing_to_active() {
                driveToOutgoing("139");
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "139");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("OUTGOING → IDLE（取消/失败）")
            void outgoing_to_idle() {
                driveToOutgoing("139");
                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("ACTIVE → HELD（保持）")
            void active_to_held() {
                driveToActive("138");
                cb.onCallStateChanged(RawState.CALL_STATE_HELD, "138");
                assertEquals(CallState.HELD, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("ACTIVE → IDLE（挂断）")
            void active_to_idle() {
                driveToActive("138");
                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("HELD → ACTIVE（恢复）")
            void held_to_active() {
                driveToHeld("138");
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("HELD → IDLE（挂断）")
            void held_to_idle() {
                driveToHeld("138");
                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("非法转移 IDLE → ACTIVE 被拒绝")
            void illegal_idle_to_active() {
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("非法状态转移，已忽略", viewModel.getErrorMessage().getValue());
            }

            @Test
            @DisplayName("非法转移 IDLE → HELD 被拒绝")
            void illegal_idle_to_held() {
                cb.onCallStateChanged(RawState.CALL_STATE_HELD, "138");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("非法状态转移，已忽略", viewModel.getErrorMessage().getValue());
            }

            @Test
            @DisplayName("非法转移 INCOMING → HELD 被拒绝")
            void illegal_incoming_to_held() {
                driveToIncoming("138");
                cb.onCallStateChanged(RawState.CALL_STATE_HELD, "138");
                assertEquals(CallState.INCOMING, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("非法转移 ACTIVE → OUTGOING 被拒绝")
            void illegal_active_to_outgoing() {
                driveToActive("138");
                cb.onCallStateChanged(RawState.CALL_STATE_OUTGOING, "138");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
            }

            @Test
            @DisplayName("重复事件去重：连续发相同状态被忽略")
            void duplicate_event_ignored() {
                driveToIncoming("138");
                cb.onCallStateChanged(RawState.CALL_STATE_INCOMING, "999");
                assertEquals("138", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("非 IDLE 转移时 number 为空不更新号码")
            void non_idle_transition_emptyNumber_keepsOldNumber() {
                driveToIncoming("138");
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
                assertEquals("138", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("非 IDLE 转移时 number 为 null 不更新号码")
            void non_idle_transition_nullNumber_keepsOldNumber() {
                driveToIncoming("138");
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, null);
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
                assertEquals("138", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("未知 rawState 映射为 IDLE（去重不处理）")
            void unknown_rawState_mappedToIdle() {
                cb.onCallStateChanged(999, "138");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            }
        }

        // ==================== 连接状态测试 ====================

        @Nested
        @DisplayName("连接状态")
        class ConnectionTests {

            @Test
            @DisplayName("连接成功更新设备名")
            void connected() {
                cb.onConnectionStateChanged(true, "carbt");
                assertEquals(true, viewModel.getConnected().getValue());
                assertEquals("carbt", viewModel.getDeviceName().getValue());
            }

            @Test
            @DisplayName("断开连接清空设备名、重置通话状态")
            void disconnected_resets() {
                driveToActive("138");
                cb.onConnectionStateChanged(false, "carbt");
                assertEquals(false, viewModel.getConnected().getValue());
                assertEquals("", viewModel.getDeviceName().getValue());
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("stop 后连接回调被忽略")
            void stop_thenConnectionCallback_ignored() {
                viewModel.stop();
                cb.onConnectionStateChanged(true, "ghost");
                assertEquals(false, viewModel.getConnected().getValue());
                assertEquals("", viewModel.getDeviceName().getValue());
            }
        }

        // ==================== acceptCall 测试 ====================

        @Nested
        @DisplayName("acceptCall")
        class AcceptCallTests {

            @Test
            @DisplayName("未连接时报错，不调用 hfpClient")
            void notConnected() {
                Mockito.when(hfpClient.isConnected()).thenReturn(false);
                viewModel.acceptCall();
                assertEquals("蓝牙未连接，无法操作", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).acceptCall();
            }

            @Test
            @DisplayName("非 INCOMING 状态报错（在 OUTGOING 状态）")
            void notIncoming_inOutgoing() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToOutgoing("138");
                viewModel.acceptCall();
                assertEquals("当前状态不允许接听", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).acceptCall();
            }

            @Test
            @DisplayName("INCOMING 状态下接听成功")
            void success() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToIncoming("138");
                viewModel.acceptCall();
                Mockito.verify(hfpClient).acceptCall();
            }
        }

        // ==================== rejectCall 测试 ====================

        @Nested
        @DisplayName("rejectCall")
        class RejectCallTests {

            @Test
            @DisplayName("未连接时报错")
            void notConnected() {
                Mockito.when(hfpClient.isConnected()).thenReturn(false);
                viewModel.rejectCall();
                assertEquals("蓝牙未连接，无法操作", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).rejectCall();
            }

            @Test
            @DisplayName("非 INCOMING 状态报错（在 OUTGOING 状态）")
            void notIncoming_inOutgoing() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToOutgoing("138");
                viewModel.rejectCall();
                assertEquals("当前状态不允许拒接", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).rejectCall();
            }

            @Test
            @DisplayName("INCOMING 状态下拒接成功")
            void success() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToIncoming("138");
                viewModel.rejectCall();
                Mockito.verify(hfpClient).rejectCall();
            }
        }

        // ==================== hangupCall 测试 ====================

        @Nested
        @DisplayName("hangupCall")
        class HangupCallTests {

            @Test
            @DisplayName("未连接时报错")
            void notConnected() {
                Mockito.when(hfpClient.isConnected()).thenReturn(false);
                viewModel.hangupCall();
                assertEquals("蓝牙未连接，无法操作", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).hangupCall();
            }

            @Test
            @DisplayName("非 ACTIVE/HELD 状态报错（在 OUTGOING 状态）")
            void notActiveOrHeld_inOutgoing() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToOutgoing("138");
                viewModel.hangupCall();
                assertEquals("当前状态不允许挂断", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).hangupCall();
            }

            @Test
            @DisplayName("ACTIVE 状态挂断成功")
            void success_active() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToActive("138");
                viewModel.hangupCall();
                Mockito.verify(hfpClient).hangupCall();
            }

            @Test
            @DisplayName("HELD 状态挂断成功")
            void success_held() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToHeld("138");
                viewModel.hangupCall();
                Mockito.verify(hfpClient).hangupCall();
            }
        }

        // ==================== holdCall 测试 ====================

        @Nested
        @DisplayName("holdCall")
        class HoldCallTests {

            @Test
            @DisplayName("未连接时报错")
            void notConnected() {
                Mockito.when(hfpClient.isConnected()).thenReturn(false);
                viewModel.holdCall();
                assertEquals("蓝牙未连接，无法操作", viewModel.getErrorMessage().getValue());
            }

            @Test
            @DisplayName("非 ACTIVE 状态报错（在 OUTGOING 状态）")
            void notActive_inOutgoing() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToOutgoing("138");
                viewModel.holdCall();
                assertEquals("当前状态不允许保持", viewModel.getErrorMessage().getValue());
            }

            @Test
            @DisplayName("ACTIVE 状态保持成功（无错误）")
            void success() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToActive("138");
                viewModel.holdCall();
                assertNull(viewModel.getErrorMessage().getValue());
            }
        }

        // ==================== resumeCall 测试 ====================

        @Nested
        @DisplayName("resumeCall")
        class ResumeCallTests {

            @Test
            @DisplayName("未连接时报错")
            void notConnected() {
                Mockito.when(hfpClient.isConnected()).thenReturn(false);
                viewModel.resumeCall();
                assertEquals("蓝牙未连接，无法操作", viewModel.getErrorMessage().getValue());
            }

            @Test
            @DisplayName("非 HELD 状态报错（在 ACTIVE 状态）")
            void notHeld_inActive() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToActive("138");
                viewModel.resumeCall();
                assertEquals("当前状态不允许恢复", viewModel.getErrorMessage().getValue());
            }

            @Test
            @DisplayName("HELD 状态恢复成功（无错误）")
            void success() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToHeld("138");
                viewModel.resumeCall();
                assertNull(viewModel.getErrorMessage().getValue());
            }
        }

        // ==================== dial 测试 ====================

        @Nested
        @DisplayName("dial")
        class DialTests {

            @Test
            @DisplayName("未连接时报错")
            void notConnected() {
                Mockito.when(hfpClient.isConnected()).thenReturn(false);
                viewModel.dial("123");
                assertEquals("蓝牙未连接，无法拨号", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).dial("123");
            }

            @Test
            @DisplayName("空号码报错")
            void emptyNumber() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                viewModel.dial("");
                assertEquals("号码不能为空", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).dial("");
            }

            @Test
            @DisplayName("null 号码报错")
            void nullNumber() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                viewModel.dial(null);
                assertEquals("号码不能为空", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).dial(null);
            }

            @Test
            @DisplayName("非 IDLE 状态报错（在 INCOMING 状态）")
            void notIdle_inIncoming() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                driveToIncoming("999");
                viewModel.dial("123");
                assertEquals("当前状态不允许拨号", viewModel.getErrorMessage().getValue());
                Mockito.verify(hfpClient, Mockito.never()).dial("123");
            }

            @Test
            @DisplayName("IDLE 状态拨号成功")
            void success() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);
                viewModel.dial("123");
                Mockito.verify(hfpClient).dial("123");
            }
        }

        // ==================== 完整流程组合测试 ====================

        @Nested
        @DisplayName("完整流程")
        class EndToEndTests {

            @Test
            @DisplayName("来电接听 → 挂断全流程")
            void incomingCall_accept_hangup() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);

                driveToIncoming("138");
                assertEquals(CallState.INCOMING, viewModel.getCallState().getValue());

                viewModel.acceptCall();
                Mockito.verify(hfpClient).acceptCall();
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "138");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());
                assertEquals("138", viewModel.getPhoneNumber().getValue());

                viewModel.hangupCall();
                Mockito.verify(hfpClient).hangupCall();
                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("来电拒接全流程")
            void incomingCall_reject() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);

                driveToIncoming("138");
                viewModel.rejectCall();
                Mockito.verify(hfpClient).rejectCall();

                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
                assertEquals("", viewModel.getPhoneNumber().getValue());
            }

            @Test
            @DisplayName("拨号 → 对方接听 → 保持 → 恢复 → 挂断全流程")
            void dial_active_hold_resume_hangup() {
                Mockito.when(hfpClient.isConnected()).thenReturn(true);

                viewModel.dial("139");
                Mockito.verify(hfpClient).dial("139");
                cb.onCallStateChanged(RawState.CALL_STATE_OUTGOING, "139");
                assertEquals(CallState.OUTGOING, viewModel.getCallState().getValue());

                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "139");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());

                viewModel.holdCall();
                cb.onCallStateChanged(RawState.CALL_STATE_HELD, "139");
                assertEquals(CallState.HELD, viewModel.getCallState().getValue());

                viewModel.resumeCall();
                cb.onCallStateChanged(RawState.CALL_STATE_ACTIVE, "139");
                assertEquals(CallState.ACTIVE, viewModel.getCallState().getValue());

                viewModel.hangupCall();
                Mockito.verify(hfpClient).hangupCall();
                cb.onCallStateChanged(RawState.CALL_STATE_IDLE, "");
                assertEquals(CallState.IDLE, viewModel.getCallState().getValue());
            }
        }
    }
}
