package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.service.GrowthSampleService;
import com.agriva.fishery.service.MortalityService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.fishery.service.TreatmentService;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/v1/fishery")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class FisheryLogExportController {

    private static final DateTimeFormatter FILE_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final MortalityService mortalityService;
    private final GrowthSampleService growthSampleService;
    private final TreatmentService treatmentService;
    private final PondStockService pondStockService;

    @GetMapping("/mortality/export")
    public void exportMortality(
            @AuthenticationPrincipal AuthenticatedUser u,
            HttpServletResponse response,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
            throws IOException {
        prepare(response, "mortality");
        try (PrintWriter w = response.getWriter()) {
            mortalityService.exportToCsv(u.farmId(), w, from, to);
        }
    }

    @GetMapping("/samples/export")
    public void exportSamples(
            @AuthenticationPrincipal AuthenticatedUser u,
            HttpServletResponse response,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
            throws IOException {
        prepare(response, "growth-samples");
        try (PrintWriter w = response.getWriter()) {
            growthSampleService.exportToCsv(u.farmId(), w, from, to);
        }
    }

    @GetMapping("/treatments/export")
    public void exportTreatments(
            @AuthenticationPrincipal AuthenticatedUser u,
            HttpServletResponse response,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
            throws IOException {
        prepare(response, "treatments");
        try (PrintWriter w = response.getWriter()) {
            treatmentService.exportToCsv(u.farmId(), w, from, to);
        }
    }

    @GetMapping("/harvests/export")
    public void exportHarvests(
            @AuthenticationPrincipal AuthenticatedUser u,
            HttpServletResponse response,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
            throws IOException {
        prepare(response, "harvests");
        try (PrintWriter w = response.getWriter()) {
            pondStockService.exportHarvestsToCsv(u.farmId(), w, from, to);
        }
    }

    private static void prepare(HttpServletResponse response, String prefix) {
        response.setContentType("text/csv");
        String filename = "fishery-" + prefix + "-" + LocalDateTime.now().format(FILE_TS) + ".csv";
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
    }
}