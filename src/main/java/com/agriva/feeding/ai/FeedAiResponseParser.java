package com.agriva.feeding.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class FeedAiResponseParser {

    private final ObjectMapper objectMapper;

    public FeedAiProposal parse(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            List<FeedAiProposal.IngredientLine> lines = new ArrayList<>();
            for (JsonNode line : root.path("ingredientLines")) {
                lines.add(new FeedAiProposal.IngredientLine(
                        line.path("ingredientId").asText(null),
                        new BigDecimal(line.path("inclusionPercent").asText("0")),
                        line.path("reason").asText(null)));
            }
            return new FeedAiProposal(
                    root.path("recommendation").asText(""),
                    lines,
                    readStringList(root.path("warnings")),
                    readStringList(root.path("assumptions")));
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Failed to parse AI response as FeedAiProposal: " + e.getMessage(), e);
        }
    }

    private static List<String> readStringList(JsonNode arr) {
        List<String> out = new ArrayList<>();
        if (arr.isArray()) {
            arr.forEach(n -> out.add(n.asText()));
        }
        return out;
    }
}