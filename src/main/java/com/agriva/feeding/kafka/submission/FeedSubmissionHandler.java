package com.agriva.feeding.kafka.submission;

public interface FeedSubmissionHandler {

    FeedSubmissionType type();

    void handle(FeedSubmissionEvent event);
}