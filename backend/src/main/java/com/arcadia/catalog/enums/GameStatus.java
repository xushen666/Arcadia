package com.arcadia.catalog.enums;
// AI 辅助生成（S4.2）：数据库枚举按 S1.2 的固定值映射。
public enum GameStatus {
    DRAFT, ON_SALE, OFF_SALE, ARCHIVED;
    public int code() { return ordinal(); }
    public static GameStatus fromCode(int code) { return values()[code]; }
}
