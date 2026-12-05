package com.arcadia.user.dto;

import com.fasterxml.jackson.annotation.JsonSetter;

// AI 辅助生成（S4.1）：个人资料 PATCH DTO（S1.3 API-05），仅开放 nickname 并区分字段缺失与显式 null。
public class UpdateProfileDTO {
    private String nickname;
    private boolean nicknamePresent;

    public String getNickname() {
        return nickname;
    }

    @JsonSetter("nickname")
    public void setNickname(String nickname) {
        this.nickname = nickname;
        this.nicknamePresent = true;
    }

    public boolean isNicknamePresent() {
        return nicknamePresent;
    }
}
