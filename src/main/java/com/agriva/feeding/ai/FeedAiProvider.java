package com.agriva.feeding.ai;

public interface FeedAiProvider {

    FeedAiProposal generate(FeedAiContext context);

    String providerName();

    String modelName();
}