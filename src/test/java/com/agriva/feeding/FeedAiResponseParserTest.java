package com.agriva.feeding;

import com.agriva.feeding.ai.FeedAiProposal;
import com.agriva.feeding.ai.FeedAiResponseParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeedAiResponseParserTest {

    private final FeedAiResponseParser parser = new FeedAiResponseParser(new ObjectMapper());

    @Test
    void parsesCompleteProposal() {
        String json = """
                {
                  "recommendation": "Balanced starter mix",
                  "ingredientLines": [
                    {"ingredientId": "11111111-1111-1111-1111-111111111111",
                     "inclusionPercent": 45.5, "reason": "protein"},
                    {"ingredientId": "22222222-2222-2222-2222-222222222222",
                     "inclusionPercent": 54.5, "reason": "energy"}
                  ],
                  "warnings": ["check moisture"],
                  "assumptions": ["stock as of today"]
                }
                """;

        FeedAiProposal p = parser.parse(json);

        assertThat(p.recommendation()).isEqualTo("Balanced starter mix");
        assertThat(p.ingredientLines()).hasSize(2);
        assertThat(p.ingredientLines().get(0).ingredientId())
                .isEqualTo("11111111-1111-1111-1111-111111111111");
        assertThat(p.ingredientLines().get(0).inclusionPercent()).isEqualByComparingTo("45.5");
        assertThat(p.warnings()).containsExactly("check moisture");
        assertThat(p.assumptions()).containsExactly("stock as of today");
    }

    @Test
    void missingOptionalFieldsDefaultToEmpty() {
        String json = """
                {
                  "recommendation": "Minimal",
                  "ingredientLines": []
                }
                """;

        FeedAiProposal p = parser.parse(json);
        assertThat(p.recommendation()).isEqualTo("Minimal");
        assertThat(p.ingredientLines()).isEmpty();
        assertThat(p.warnings()).isEmpty();
        assertThat(p.assumptions()).isEmpty();
    }

    @Test
    void malformedJsonThrows() {
        assertThatThrownBy(() -> parser.parse("{ not json"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to parse");
    }

    @Test
    void invalidInclusionPercentThrows() {
        String json = """
                {
                  "recommendation": "bad",
                  "ingredientLines": [
                    {"ingredientId": "abc", "inclusionPercent": "not-a-number", "reason": "r"}
                  ]
                }
                """;

        assertThatThrownBy(() -> parser.parse(json))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to parse");
    }
}