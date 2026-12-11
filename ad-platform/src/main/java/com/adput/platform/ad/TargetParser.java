package com.adput.platform.ad;

import com.adput.common.dto.AdTarget;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/** {@code target_json} 与 {@link AdTarget} 互转。解析容忍未知字段（历史数据里可能残留多余键）。 */
public final class TargetParser {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private TargetParser() {
    }

    public static String toJson(AdTarget target) {
        if (target == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(target);
        } catch (Exception e) {
            throw new IllegalStateException("target 序列化失败", e);
        }
    }

    public static AdTarget parse(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, AdTarget.class);
        } catch (Exception e) {
            return null;
        }
    }
}
