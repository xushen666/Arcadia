package com.arcadia.catalog.dto;
import com.arcadia.catalog.enums.*;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.HashSet;
import java.util.Set;
// AI 辅助生成（S4.2）：区分缺失字段与显式 null；不绑定持久化实体。
public class CreatePromotionDTO {
    private final Set<String> present = new HashSet<>();
    public boolean has(String field) { return present.contains(field); }
    public boolean empty() { return present.isEmpty(); }
    private String gameId;
    public String getGameId() { return gameId; }
    @JsonSetter("gameId") public void setGameId(String value) { gameId=value; present.add("gameId"); }
    private String name;
    public String getName() { return name; }
    @JsonSetter("name") public void setName(String value) { name=value; present.add("name"); }
    private String salePrice;
    public String getSalePrice() { return salePrice; }
    @JsonSetter("salePrice") public void setSalePrice(String value) { salePrice=value; present.add("salePrice"); }
    private String startAt;
    public String getStartAt() { return startAt; }
    @JsonSetter("startAt") public void setStartAt(String value) { startAt=value; present.add("startAt"); }
    private String endAt;
    public String getEndAt() { return endAt; }
    @JsonSetter("endAt") public void setEndAt(String value) { endAt=value; present.add("endAt"); }
    private Boolean enabled;
    public Boolean getEnabled() { return enabled; }
    @JsonSetter("enabled") public void setEnabled(Boolean value) { enabled=value; present.add("enabled"); }
}
