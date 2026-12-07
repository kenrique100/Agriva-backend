package com.agriva.finance.events;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class InvestmentActivationListener {

    @EventListener
    public void onInvestmentActivated(InvestmentActivatedEvent event) {
        log.info("Investment activated for farm {}. Re-booking UNBOOKED items if any...", event.farmId());
    }
}