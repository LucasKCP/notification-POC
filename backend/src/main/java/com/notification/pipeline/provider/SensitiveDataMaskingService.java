package com.notification.pipeline.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SensitiveDataMaskingService {

    private final ObjectMapper objectMapper;

    public String maskDestination(String destination, String provider) {
        if (destination == null || destination.isBlank()) {
            return destination;
        }
        if (destination.contains("@")) {
            int atIndex = destination.indexOf('@');
            String local = destination.substring(0, atIndex);
            String domain = destination.substring(atIndex);
            String visiblePrefix = local.isEmpty() ? "" : local.substring(0, 1);
            return visiblePrefix + "***" + domain;
        }
        String digitsOnly = destination.replaceAll("[^0-9]", "");
        if (!digitsOnly.isEmpty()) {
            String suffix = digitsOnly.length() <= 4 ? digitsOnly : digitsOnly.substring(digitsOnly.length() - 4);
            return "***" + suffix;
        }
        if (provider != null && provider.toUpperCase(Locale.ROOT).contains("PUSH")) {
            return maskToken(destination);
        }
        return "***";
    }

    public JsonNode maskPayload(JsonNode payload) {
        if (payload == null || payload.isNull()) {
            return payload;
        }
        return maskNode(payload);
    }

    private JsonNode maskNode(JsonNode node) {
        if (node.isObject()) {
            ObjectNode copy = objectMapper.createObjectNode();
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                copy.set(field.getKey(), maskField(field.getKey(), field.getValue()));
            }
            return copy;
        }
        if (node.isArray()) {
            ArrayNode copy = objectMapper.createArrayNode();
            node.forEach(item -> copy.add(maskNode(item)));
            return copy;
        }
        if (node.isTextual()) {
            return objectMapper.getNodeFactory().textNode("***");
        }
        return node.deepCopy();
    }

    private JsonNode maskField(String fieldName, JsonNode value) {
        String normalized = fieldName.toLowerCase(Locale.ROOT);
        if (normalized.contains("body") || normalized.contains("title") || normalized.contains("message")) {
            return objectMapper.getNodeFactory().textNode("[MASKED]");
        }
        if (normalized.contains("destination") || normalized.contains("email")) {
            return objectMapper.getNodeFactory().textNode(maskDestination(value.asText(), null));
        }
        if (normalized.contains("phone") || normalized.contains("mobile")) {
            return objectMapper.getNodeFactory().textNode(maskDestination(value.asText(), null));
        }
        if (normalized.contains("token")) {
            if (value.isArray()) {
                ArrayNode tokens = objectMapper.createArrayNode();
                value.forEach(item -> tokens.add(maskToken(item.asText())));
                return tokens;
            }
            return objectMapper.getNodeFactory().textNode(maskToken(value.asText()));
        }
        return maskNode(value);
    }

    private String maskToken(String token) {
        if (token == null || token.isBlank()) {
            return token;
        }
        if (token.length() <= 8) {
            return "***";
        }
        return token.substring(0, 4) + "***" + token.substring(token.length() - 4);
    }
}
