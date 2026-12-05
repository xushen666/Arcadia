package com.arcadia.common.json;

import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

// AI 辅助生成（S4.1）：遵循 S1.3 §2.3，仅接受规范化正整数 JSON 字符串作为业务 ID，拒绝 JSON 数字与前导零。
public class IdStringDeserializer extends ValueDeserializer<Long> {
    private static final Pattern CANONICAL_ID = Pattern.compile("^[1-9][0-9]{0,18}$");

    @Override
    public Long deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
        if (p.currentToken() != JsonToken.VALUE_STRING) {
            return (Long) ctxt.handleUnexpectedToken(Long.class, p);
        }
        String raw = p.getString();
        if (raw == null || !CANONICAL_ID.matcher(raw).matches()) {
            return (Long) ctxt.handleWeirdStringValue(Long.class, raw, "ID must be a canonical positive integer string");
        }
        try {
            return Long.valueOf(raw);
        } catch (NumberFormatException ex) {
            return (Long) ctxt.handleWeirdStringValue(Long.class, raw, "ID out of Long range");
        }
    }
}
