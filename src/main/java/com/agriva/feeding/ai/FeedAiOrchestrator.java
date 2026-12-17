package com.agriva.feeding.ai;

import com.agriva.feeding.config.FeedAiProperties;
import com.agriva.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class FeedAiOrchestrator {

    private final FeedAiProvider provider;
    private final FeedAiProperties properties;
    private final FeedAiValidator validator;

    public FeedAiResult generate(FeedAiContext ctx) {
        if (!properties.isEnabled()) {
            throw new BusinessException("AI formulation forecast is not enabled");
        }

        FeedAiProposal proposal = null;
        String failureReason = null;
        for (int attempt = 1; attempt <= properties.getMaxAttempts(); attempt++) {
            try {
                proposal = provider.generate(ctx);
                break;
            } catch (Exception e) {
                log.warn("AI attempt {}/{} failed: {}",
                        attempt, properties.getMaxAttempts(), e.getMessage());
                failureReason = e.getMessage();
            }
        }
        if (proposal == null) {
            throw new BusinessException(
                    "AI generation failed after " + properties.getMaxAttempts()
                            + " attempts. Last error: " + failureReason);
        }

        List<String> validationErrors = new ArrayList<>();
        if (properties.isValidateResponse()) {
            validationErrors = validator.validate(ctx, proposal);
        }
        return new FeedAiResult(proposal, validationErrors);
    }

    public record FeedAiResult(FeedAiProposal proposal, List<String> validationErrors) {
        public boolean valid() { return validationErrors.isEmpty(); }
    }
}