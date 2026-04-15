package com.example.btphone.model;

/**
 * 通话状态枚举 —— 蓝牙电话状态机的核心状态定义
 * <p>
 * 每个枚举值代表状态机的一个阶段，displayText 用于直接绑定到 UI 显示。
 * 设计为枚举而非 int 常量，是为了利用编译期类型安全，避免非法状态值传入。
 */
public enum CallState {

    IDLE("空闲"),
    INCOMING("来电中"),
    OUTGOING("拨号中"),
    ACTIVE("通话中"),
    HELD("保持中");

    private final String displayText;

    CallState(String displayText) {
        this.displayText = displayText;
    }

    /**
     * 获取该状态对应的中文显示文本，供 UI 层直接使用
     */
    public String getDisplayText() {
        return displayText;
    }
}
