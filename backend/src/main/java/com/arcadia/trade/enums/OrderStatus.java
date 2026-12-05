package com.arcadia.trade.enums;
// AI 辅助生成（S4.4）：冻结的交易契约。
public enum OrderStatus {PENDING,COMPLETED,CANCELLED; public int code(){return ordinal();}public static OrderStatus fromCode(int n){return values()[n];}}
