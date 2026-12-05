package com.arcadia.catalog.dto;
import com.arcadia.catalog.enums.*;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.HashSet;
import java.util.Set;
// AI 辅助生成（S4.2）：区分缺失字段与显式 null；不绑定持久化实体。
public class CreateTermDTO {
    private final Set<String> present = new HashSet<>();
    public boolean has(String field) { return present.contains(field); }
    public boolean empty() { return present.isEmpty(); }
    private String name;
    public String getName() { return name; }
    @JsonSetter("name") public void setName(String value) { name=value; present.add("name"); }
    private TermType type;
    public TermType getType() { return type; }
    @JsonSetter("type") public void setType(TermType value) { type=value; present.add("type"); }
    private Integer sortOrder;
    public Integer getSortOrder() { return sortOrder; }
    @JsonSetter("sortOrder") public void setSortOrder(Integer value) { sortOrder=value; present.add("sortOrder"); }
}
