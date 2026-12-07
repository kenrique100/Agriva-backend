package com.agriva.fishery.controller;

import com.agriva.fishery.model.entity.CostBooking;
import com.agriva.fishery.service.CostBookingService;
import com.agriva.shared.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/cost-bookings")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('MASTER','ADMIN')")
public class CostBookingController {

    private final CostBookingService costBookingService;

    @GetMapping
    public ResponseEntity<List<CostBooking>> getBookings(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(costBookingService.getBookings(u.farmId(), status));
    }

    @PostMapping("/{sourceType}/{sourceId}/book")
    public ResponseEntity<Void> bookSingle(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable String sourceType,
            @PathVariable UUID sourceId) {
        CostBooking booking = costBookingService.findBySource(u.farmId(), sourceType, sourceId);
        if (booking != null) {
            costBookingService.attemptBooking(booking.getId(), u.userId());
        }
        return ResponseEntity.ok().build();
    }

    @PostMapping("/book-all")
    public ResponseEntity<Void> bookAll(@AuthenticationPrincipal AuthenticatedUser u) {
        costBookingService.bookAll(u.farmId(), u.userId());
        return ResponseEntity.ok().build();
    }
}