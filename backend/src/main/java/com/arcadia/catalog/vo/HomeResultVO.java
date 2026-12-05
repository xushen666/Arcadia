package com.arcadia.catalog.vo;
import com.arcadia.catalog.enums.*;
import java.time.*;
import java.util.List;
// AI 辅助生成（S4.2）：HTTP 白名单投影，ID 和金额均为字符串。
public record HomeResultVO(List<GameCardVO> featured, List<GameCardVO> popular, List<GameCardVO> discounted, List<GameCardVO> newReleases) {}
