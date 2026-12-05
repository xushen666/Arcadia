package com.arcadia.operation.enums;
// AI 辅助生成（S4.6）：只读业务统计及日志查询，不增加统计表。
public enum ActivityType { VIEW,PURCHASE;public int code(){return ordinal();}public static ActivityType fromCode(int n){return values()[n];}}
