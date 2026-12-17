package com.agriva.feeding.ai.provider;

import com.agriva.feeding.ai.FeedAiContext;
import com.agriva.feeding.ai.FeedAiPromptFactory;
import com.agriva.feeding.ai.FeedAiProposal;
import com.agriva.feeding.ai.FeedAiProvider;
import com.agriva.feeding.ai.FeedAiResponseParser;
import com.agriva.feeding.config.FeedAiProperties;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnExpression("!T(org.springframework.util.StringUtils).isEmpty('${agriva.feeding.ai.api-key:}')")
public class GeminiFeedAiProvider implements FeedAiProvider {

    private final Client geminiClient;
    private final FeedAiProperties properties;
    private final FeedAiPromptFactory promptFactory;
    private final FeedAiResponseParser responseParser;

    @Override
    public FeedAiProposal generate(FeedAiContext context) {
        String prompt = promptFactory.build(context);

        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .responseSchema(buildSchema())
                .candidateCount(1)
                .maxOutputTokens(properties.getMaxOutputTokens())
                .build();

        GenerateContentResponse response = geminiClient.models.generateContent(
                properties.getModel(), prompt, config);

        String text = response.text();
        if (text == null || text.isBlank()) {
            throw new IllegalStateException("Gemini returned an empty response");
        }
        return responseParser.parse(text);
    }

    @Override public String providerName() { return "gemini"; }
    @Override public String modelName() { return properties.getModel(); }

    private Schema buildSchema() {
        Schema lineSchema = Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(Map.of(
                        "ingredientId", Schema.builder().type(Type.Known.STRING).build(),
                        "inclusionPercent", Schema.builder().type(Type.Known.NUMBER).build(),
                        "reason", Schema.builder().type(Type.Known.STRING).build()))
                .required(List.of("ingredientId", "inclusionPercent", "reason"))
                .build();

        Schema stringArray = Schema.builder()
                .type(Type.Known.ARRAY)
                .items(Schema.builder().type(Type.Known.STRING).build())
                .build();

        return Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(Map.of(
                        "recommendation", Schema.builder().type(Type.Known.STRING).build(),
                        "ingredientLines", Schema.builder()
                                .type(Type.Known.ARRAY)
                                .items(lineSchema)
                                .build(),
                        "warnings", stringArray,
                        "assumptions", stringArray))
                .required(List.of("recommendation", "ingredientLines", "warnings", "assumptions"))
                .build();
    }
}