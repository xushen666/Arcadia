package com.arcadia.common.json;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

// AI 辅助生成（S4.1）：遵循 S1.3 §2.3，按契约选择性将业务 ID (Long) 序列化为十进制字符串。
public class IdStringSerializer extends ValueSerializer<Long> {
    @Override
    public void serialize(Long value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
        if (value == null) {
            gen.writeNull();
        } else {
            gen.writeString(Long.toString(value));
        }
    }
}
