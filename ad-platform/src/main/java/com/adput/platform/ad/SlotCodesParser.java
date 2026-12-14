package com.adput.platform.ad;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

/** {@code slot_codes}（JSON 数组）与 {@code List<String>} 互转。空值一律当「未配置投放位置」。 */
public final class SlotCodesParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> TYPE = new TypeReference<>() {
    };

    private SlotCodesParser() {
    }

    public static String toJson(List<String> slotCodes) {
        if (slotCodes == null || slotCodes.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(slotCodes);
        } catch (Exception e) {
            throw new IllegalStateException("slot_codes 序列化失败", e);
        }
    }

    /** 解析失败或为空都返回空列表：调用方按「未配置 = 不投」处理。 */
    public static List<String> parse(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> codes = MAPPER.readValue(json, TYPE);
            return codes == null ? List.of() : codes;
        } catch (Exception e) {
            return List.of();
        }
    }
}
