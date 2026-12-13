package com.agriva.feeding;

import com.agriva.feeding.ai.FeedAiContext;
import com.agriva.feeding.ai.FeedAiProposal;
import com.agriva.feeding.ai.FeedAiValidator;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FeedAiValidatorTest {

    private final FeedAiValidator validator = new FeedAiValidator();

    private FeedAiContext.AvailableIngredientLine soya(UUID id) {
        return new FeedAiContext.AvailableIngredientLine(
                id, "Soya", "KG", new BigDecimal("1000"),
                new BigDecimal("1.00"), new BigDecimal("44"));
    }

    private FeedAiContext.AvailableIngredientLine maize(UUID id) {
        return new FeedAiContext.AvailableIngredientLine(
                id, "Maize", "KG", new BigDecimal("1000"),
                new BigDecimal("0.50"), new BigDecimal("9"));
    }

    private FeedAiContext context(List<FeedAiContext.AvailableIngredientLine> available,
                                  List<FeedAiContext.NutrientRequirementLine> reqs) {
        return new FeedAiContext(
                UUID.randomUUID(), UUID.randomUUID(), ConsumerType.POULTRY,
                null, "CHICKEN", "MEAT", "STARTER",
                100L, new BigDecimal("500"), new BigDecimal("50"),
                new BigDecimal("100"), available, reqs);
    }

    @Test
    void validProposalNoErrors() {
        UUID soyaId = UUID.randomUUID();
        UUID maizeId = UUID.randomUUID();
        FeedAiContext ctx = context(
                List.of(soya(soyaId), maize(maizeId)),
                List.of(new FeedAiContext.NutrientRequirementLine(
                        NutrientCode.CRUDE_PROTEIN, new BigDecimal("20"),
                        new BigDecimal("22"), new BigDecimal("24"), "%")));

        FeedAiProposal proposal = new FeedAiProposal(
                "Balanced mix",
                List.of(new FeedAiProposal.IngredientLine(soyaId.toString(),
                                new BigDecimal("50"), "protein source"),
                        new FeedAiProposal.IngredientLine(maizeId.toString(),
                                new BigDecimal("50"), "energy source")),
                List.of(), List.of());

        assertThat(validator.validate(ctx, proposal)).isEmpty();
    }

    @Test
    void unknownIngredientIdRejected() {
        FeedAiContext ctx = context(List.of(soya(UUID.randomUUID())), List.of());
        FeedAiProposal proposal = new FeedAiProposal(
                "x",
                List.of(new FeedAiProposal.IngredientLine(UUID.randomUUID().toString(),
                        new BigDecimal("100"), "r")),
                List.of(), List.of());

        List<String> errors = validator.validate(ctx, proposal);
        assertThat(errors).anyMatch(e -> e.contains("Unknown ingredientId"));
    }

    @Test
    void zeroInclusionRejected() {
        UUID soyaId = UUID.randomUUID();
        FeedAiContext ctx = context(List.of(soya(soyaId)), List.of());
        FeedAiProposal proposal = new FeedAiProposal(
                "x",
                List.of(new FeedAiProposal.IngredientLine(soyaId.toString(),
                        BigDecimal.ZERO, "r")),
                List.of(), List.of());

        List<String> errors = validator.validate(ctx, proposal);
        assertThat(errors).anyMatch(e -> e.contains("Invalid inclusionPercent"));
    }

    @Test
    void inclusionOverHundredRejected() {
        UUID soyaId = UUID.randomUUID();
        FeedAiContext ctx = context(List.of(soya(soyaId)), List.of());
        FeedAiProposal proposal = new FeedAiProposal(
                "x",
                List.of(new FeedAiProposal.IngredientLine(soyaId.toString(),
                        new BigDecimal("150"), "r")),
                List.of(), List.of());

        List<String> errors = validator.validate(ctx, proposal);
        assertThat(errors).anyMatch(e -> e.contains("Invalid inclusionPercent"));
    }

    @Test
    void sumNotHundredRejected() {
        UUID soyaId = UUID.randomUUID();
        UUID maizeId = UUID.randomUUID();
        FeedAiContext ctx = context(List.of(soya(soyaId), maize(maizeId)), List.of());
        FeedAiProposal proposal = new FeedAiProposal(
                "x",
                List.of(new FeedAiProposal.IngredientLine(soyaId.toString(),
                                new BigDecimal("30"), "r"),
                        new FeedAiProposal.IngredientLine(maizeId.toString(),
                                new BigDecimal("30"), "r")),
                List.of(), List.of());

        List<String> errors = validator.validate(ctx, proposal);
        assertThat(errors).anyMatch(e -> e.contains("sum to 60"));
    }

    @Test
    void achievedCrudeProteinBelowMinimumRejected() {
        UUID soyaId = UUID.randomUUID();
        UUID maizeId = UUID.randomUUID();
        FeedAiContext ctx = context(
                List.of(soya(soyaId), maize(maizeId)),
                List.of(new FeedAiContext.NutrientRequirementLine(
                        NutrientCode.CRUDE_PROTEIN, new BigDecimal("30"),
                        new BigDecimal("32"), new BigDecimal("35"), "%")));

        FeedAiProposal proposal = new FeedAiProposal(
                "x",
                List.of(new FeedAiProposal.IngredientLine(soyaId.toString(),
                                new BigDecimal("50"), "r"),
                        new FeedAiProposal.IngredientLine(maizeId.toString(),
                                new BigDecimal("50"), "r")),
                List.of(), List.of());

        List<String> errors = validator.validate(ctx, proposal);
        assertThat(errors).anyMatch(e -> e.contains("Achieved crude protein")
                && e.contains("below the minimum"));
    }

    @Test
    void noRequirementProfileSkipsCrudeProteinCheck() {
        UUID soyaId = UUID.randomUUID();
        FeedAiContext ctx = context(List.of(soya(soyaId)), null);
        FeedAiProposal proposal = new FeedAiProposal(
                "x",
                List.of(new FeedAiProposal.IngredientLine(soyaId.toString(),
                        new BigDecimal("100"), "r")),
                List.of(), List.of());

        assertThat(validator.validate(ctx, proposal)).isEmpty();
    }
}