package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.dto.request.GrowthSampleRequest;
import com.agriva.fishery.model.dto.response.GrowthSampleResponse;
import com.agriva.fishery.model.entity.GrowthSample;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.repository.GrowthSampleRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.service.GrowthSampleService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.fishery.util.FishStageResolver;
import com.agriva.fishery.util.FisheryCsvExporter;
import com.agriva.fishery.util.FisheryPersonnelResolver;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.utils.FarmClock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class GrowthSampleServiceImpl implements GrowthSampleService {

    private final GrowthSampleRepository growthSampleRepository;
    private final PondRepository pondRepository;
    private final PondStockService pondStockService;
    private final FisheryOpsMapper mapper;
    private final FishStageResolver stageResolver;
    private final FisheryPersonnelResolver personnelResolver;
    private final FarmClock farmClock;

    @Override
    @Transactional
    public GrowthSampleResponse record(UUID pondId, GrowthSampleRequest request,
                                       UUID farmId, UUID userId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));

        String species = SpeciesNormalizer.normalize(request.getSpecies());
        if (species == null) throw new BusinessException("Species is required");

        LocalDate sampledAt = request.getSampledAt() != null
                ? request.getSampledAt() : farmClock.today(farmId);
        if (sampledAt.isAfter(farmClock.today(farmId))) {
            throw new BusinessException("Sample date cannot be in the future");
        }

        pondStockService.applyGrowthSampleIfNewer(pond, species,
                request.getAverageWeightG(), sampledAt);

        GrowthSample saved = growthSampleRepository.save(GrowthSample.builder()
                .farmId(farmId).pondId(pond.getId()).species(species)
                .averageWeightG(request.getAverageWeightG())
                .sampleSize(request.getSampleSize())
                .sampledAt(sampledAt).recordedByUserId(userId).build());

        log.info("Growth sample {} recorded for pond {} ({} avg {} g, n={})",
                saved.getId(), pondId, species, request.getAverageWeightG(),
                request.getSampleSize());
        return mapper.toResponse(saved, personnelResolver.resolveName(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<GrowthSampleResponse> listForPond(UUID pondId, UUID farmId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        Page<GrowthSample> page = growthSampleRepository.findByPondId(pondId, pageable);
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(GrowthSample::getRecordedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return page.map(g -> mapper.toResponse(g, names.get(g.getRecordedByUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to) {
        writer.println("ID,Date,Pond ID,Species,Average Weight (g),Sample Size,Stage,Recorded By");
        Page<GrowthSample> page = growthSampleRepository.findByFarmId(farmId, Pageable.unpaged());
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(GrowthSample::getRecordedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        for (GrowthSample g : page.getContent()) {
            if (from != null && g.getSampledAt().isBefore(from)) continue;
            if (to != null && g.getSampledAt().isAfter(to)) continue;
            String by = g.getRecordedByUserId() == null ? "N/A"
                    : names.getOrDefault(g.getRecordedByUserId(), "deleted-user");
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s%n",
                    g.getId(), g.getSampledAt(), g.getPondId(),
                    FisheryCsvExporter.escape(g.getSpecies()),
                    g.getAverageWeightG(), g.getSampleSize(),
                    FisheryCsvExporter.escape(stageResolver.resolve(g.getAverageWeightG())),
                    FisheryCsvExporter.escape(by));
        }
    }
}