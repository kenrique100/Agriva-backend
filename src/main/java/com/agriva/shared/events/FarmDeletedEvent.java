package com.agriva.shared.events;

import java.util.UUID;

/**
 * Published by identity when a farm is soft-deleted. Consumed by fishery to
 * cascade the soft-delete to ponds
 *
 * <p>Publish from {@code AuthServiceImpl.deleteFarmAndAllUsersInternal}:
 * <pre>{@code
 * applicationEventPublisher.publishEvent(new FarmDeletedEvent(farmId));
 * }</pre>
 */
public record FarmDeletedEvent(UUID farmId) {}