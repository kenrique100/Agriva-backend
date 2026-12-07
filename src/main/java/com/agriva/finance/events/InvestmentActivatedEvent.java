package com.agriva.finance.events;

import java.util.UUID;

public record InvestmentActivatedEvent(UUID farmId, UUID investmentId) {}