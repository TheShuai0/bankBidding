package com.bankBidding.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 时间序列化：统一输出带 +08:00 偏移的 ISO8601。
 * <p>原因：小程序 iOS 端 new Date('2026-11-15 16:06:47') 会得到 Invalid Date，
 * 必须是 '2026-11-15T16:06:47+08:00' 这种标准 ISO 串。
 */
@Configuration
public class JacksonConfig {

    public static final String OFFSET = "+08:00";
    private static final DateTimeFormatter OUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter OUT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    /** JS Number.MAX_SAFE_INTEGER：超过它的整数在 JSON.parse 后会丢精度（19 位雪花 ID 就是典型） */
    private static final long JS_MAX_SAFE = 9007199254740991L;

    /**
     * 兜底：超出 JS 安全整数范围的 Long 一律按字符串下发，避免小程序端丢精度（如 2122140338597994498 → …300）。
     * 灾备字段（金额、步长、计数）都远小于 2^53，仍然按数字下发，前端不用改类型。
     */
    static final class SafeLongSerializer extends JsonSerializer<Long> {
        @Override
        public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            if (value > JS_MAX_SAFE || value < -JS_MAX_SAFE) {
                gen.writeString(value.toString());
            } else {
                gen.writeNumber(value);
            }
        }
    }

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        JavaTimeModule module = new JavaTimeModule();
        module.addSerializer(Long.class, new SafeLongSerializer());
        module.addSerializer(Long.TYPE, new SafeLongSerializer());

        module.addSerializer(LocalDateTime.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers)
                    throws IOException {
                gen.writeString(value.format(OUT) + OFFSET);
            }
        });
        module.addDeserializer(LocalDateTime.class, new JsonDeserializer<>() {
            @Override
            public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getText() == null ? "" : p.getText().trim();
                if (text.isEmpty()) {
                    return null;
                }
                // 兼容：2026-11-18 / 2026-11-18 10:00 / 2026-11-18T10:00:00 / 带 +08:00 偏移 / 带毫秒
                text = text.replace(' ', 'T');
                if (text.length() > 19) {
                    text = text.substring(0, 19);
                }
                if (text.length() == 10) {
                    text = text + "T00:00:00";
                } else if (text.length() == 16) {
                    text = text + ":00";
                }
                try {
                    return LocalDateTime.parse(text, OUT);
                } catch (Exception e) {
                    throw com.fasterxml.jackson.databind.exc.InvalidFormatException.from(
                            p, "时间格式应为 yyyy-MM-dd HH:mm:ss（当前：" + p.getText() + "）",
                            p.getText(), LocalDateTime.class);
                }
            }
        });
        module.addSerializer(LocalDate.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDate value, JsonGenerator gen, SerializerProvider serializers)
                    throws IOException {
                gen.writeString(value.format(OUT_DATE));
            }
        });

        return builder -> builder
                .modules(module)
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}