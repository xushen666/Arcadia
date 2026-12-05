package com.arcadia.catalog.enums;
// AI 辅助生成（S4.2）：数据库枚举按 S1.2 的固定值映射。
public enum MediaType {
    COVER, HERO, SCREENSHOT;
    public int code() { return ordinal(); }
    public static MediaType fromCode(int code) { return values()[code]; }
}
