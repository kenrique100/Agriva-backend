package com.agriva.feeding;

import com.agriva.feeding.ai.AiForecastRequestConsumer;
import com.agriva.feeding.ai.FeedAiContext;
import com.agriva.feeding.ai.FeedAiOrchestrator;
import com.agriva.feeding.ai.FeedAiProposal;
import com.agriva.feeding.ai.FeedAiRequestEvent;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.FeedFormulationForecastLineRepository;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiForecastRequestConsumerTest {

    private FeedFormulationForecastRepository forecastRepo;
    private FeedFormulationForecastLineRepository lineRepo;
    private FeedAiOrchestrator orchestrator;
    private FeedJsonSerializer jsonSerializer;
    private ObjectMapper objectMapper;
    private AiForecastRequestConsumer consumer;

    @BeforeEach
    void setUp() {
        forecastRepo = Mockito.mock(FeedFormulationForecastRepository.class);
        lineRepo = Mockito.mock(FeedFormulationForecastLineRepository.class);
        orchestrator = Mockito.mock(FeedAiOrchestrator.class);
        jsonSerializer = Mockito.mock(FeedJsonSerializer.class);
        objectMapper = Mockito.mock(ObjectMapper.class);
        consumer = new AiForecastRequestConsumer(
                forecastRepo, lineRepo, orchestrator, jsonSerializer, objectMapper);
    }

    private FeedFormulationForecast forecast(UUID id, UUID farmId, AiForecastStatus status) {
        return FeedFormulationForecast.builder()
                .id(id).farmId(farmId)
                .consumerType(ConsumerType.POULTRY).species("CHICKEN")
                .targetQuantityKg(new BigDecimal("100"))
                .provider("gemini").model("test").promptVersion("v1")
                .status(status)
                .requestSnapshot("{}")
                .retryCount(0)
                .build();
    }

    private FeedAiContext emptyContext(UUID farmId, UUID userId) {
        return new FeedAiContext(
                farmId, userId, ConsumerType.POULTRY, null,
                "CHICKEN", "MEAT", "STARTER", 100L,
                new BigDecimal("500"), new BigDecimal("50"), new BigDecimal("100"),
                List.of(), List.of());
    }

    @Test
    void nullEventSkipped() {
        consumer.onRequest(null, 0, 0L);
        verify(forecastRepo, never()).findByIdAndFarmIdLive(any(), any());
    }

    @Test
    void unknownForecastSkipped() {
        UUID forecastId = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        FeedAiRequestEvent event = new FeedAiRequestEvent(
                forecastId, farmId, UUID.randomUUID(), LocalDateTime.now());

        when(forecastRepo.findByIdAndFarmIdLive(forecastId, farmId))
                .thenReturn(Optional.empty());

        consumer.onRequest(event, 0, 0L);

        verify(orchestrator, never()).generate(any());
    }

    @Test
    void terminalStatusSkipped() {
        UUID forecastId = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        FeedAiRequestEvent event = new FeedAiRequestEvent(
                forecastId, farmId, UUID.randomUUID(), LocalDateTime.now());

        when(forecastRepo.findByIdAndFarmIdLive(forecastId, farmId))
                .thenReturn(Optional.of(forecast(forecastId, farmId, AiForecastStatus.VALIDATED)));

        consumer.onRequest(event, 0, 0L);

        verify(orchestrator, never()).generate(any());
        verify(forecastRepo, never()).save(any());
    }

    @Test
    void pendingForecastProcessedAndMarkedValidated() throws Exception {
        UUID forecastId = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID soyaId = UUID.randomUUID();
        FeedAiRequestEvent event = new FeedAiRequestEvent(
                forecastId, farmId, UUID.randomUUID(), LocalDateTime.now());

        FeedFormulationForecast pending = forecast(forecastId, farmId, AiForecastStatus.PENDING);
        when(forecastRepo.findByIdAndFarmIdLive(forecastId, farmId))
                .thenReturn(Optional.of(pending));

        FeedAiContext ctx = new FeedAiContext(
                farmId, event.userId(), ConsumerType.POULTRY, null,
                "CHICKEN", "MEAT", "STARTER", 100L,
                new BigDecimal("500"), new BigDecimal("50"), new BigDecimal("100"),
                List.of(new FeedAiContext.AvailableIngredientLine(
                        soyaId, "Soya", "KG", new BigDecimal("1000"),
                        new BigDecimal("1.0"), new BigDecimal("44"))),
                List.of());
        when(objectMapper.readValue(anyString(), eq(FeedAiContext.class))).thenReturn(ctx);

        FeedAiProposal proposal = new FeedAiProposal(
                "ok",
                List.of(new FeedAiProposal.IngredientLine(
                        soyaId.toString(), new BigDecimal("100"), "r")),
                List.of(), List.of());
        when(orchestrator.generate(ctx))
                .thenReturn(new FeedAiOrchestrator.FeedAiResult(proposal, List.of()));

        when(lineRepo.findByForecastIdOrderByInclusionPercentDesc(forecastId))
                .thenReturn(List.of());

        List<AiForecastStatus> capturedStatuses = new ArrayList<>();
        when(forecastRepo.save(any(FeedFormulationForecast.class))).thenAnswer(inv -> {
            FeedFormulationForecast f = inv.getArgument(0);
            capturedStatuses.add(f.getStatus());
            return f;
        });

        consumer.onRequest(event, 0, 0L);

        assertThat(capturedStatuses).containsExactly(
                AiForecastStatus.PROCESSING,
                AiForecastStatus.VALIDATED);
        assertThat(pending.getGeneratedAt()).isNotNull();
        assertThat(pending.getErrorDetails()).isNull();
    }

    @Test
    void orchestratorFailureMarksFailed() throws Exception {
        UUID forecastId = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        FeedAiRequestEvent event = new FeedAiRequestEvent(
                forecastId, farmId, UUID.randomUUID(), LocalDateTime.now());

        FeedFormulationForecast pending = forecast(forecastId, farmId, AiForecastStatus.PENDING);
        when(forecastRepo.findByIdAndFarmIdLive(forecastId, farmId))
                .thenReturn(Optional.of(pending));
        when(objectMapper.readValue(anyString(), eq(FeedAiContext.class)))
                .thenReturn(emptyContext(farmId, event.userId()));
        when(orchestrator.generate(any()))
                .thenThrow(new RuntimeException("Gemini exploded"));

        List<AiForecastStatus> capturedStatuses = new ArrayList<>();
        when(forecastRepo.save(any(FeedFormulationForecast.class))).thenAnswer(inv -> {
            FeedFormulationForecast f = inv.getArgument(0);
            capturedStatuses.add(f.getStatus());
            return f;
        });

        consumer.onRequest(event, 0, 0L);

        assertThat(capturedStatuses).containsExactly(
                AiForecastStatus.PROCESSING,
                AiForecastStatus.FAILED);
        assertThat(pending.getErrorDetails()).contains("Gemini exploded");
        verify(lineRepo, never()).saveAll(any());
    }

    @Test
    void validationWarningsMarkGeneratedNotValidated() throws Exception {
        UUID forecastId = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID soyaId = UUID.randomUUID();
        FeedAiRequestEvent event = new FeedAiRequestEvent(
                forecastId, farmId, UUID.randomUUID(), LocalDateTime.now());

        FeedFormulationForecast pending = forecast(forecastId, farmId, AiForecastStatus.PENDING);
        when(forecastRepo.findByIdAndFarmIdLive(forecastId, farmId))
                .thenReturn(Optional.of(pending));

        FeedAiContext ctx = new FeedAiContext(
                farmId, event.userId(), ConsumerType.POULTRY, null,
                "CHICKEN", "MEAT", "STARTER", 100L,
                new BigDecimal("500"), new BigDecimal("50"), new BigDecimal("100"),
                List.of(new FeedAiContext.AvailableIngredientLine(
                        soyaId, "Soya", "KG", new BigDecimal("1000"),
                        new BigDecimal("1.0"), new BigDecimal("44"))),
                List.of());
        when(objectMapper.readValue(anyString(), eq(FeedAiContext.class))).thenReturn(ctx);

        FeedAiProposal proposal = new FeedAiProposal(
                "ok",
                List.of(new FeedAiProposal.IngredientLine(
                        soyaId.toString(), new BigDecimal("100"), "r")),
                List.of(), List.of());
        when(orchestrator.generate(ctx))
                .thenReturn(new FeedAiOrchestrator.FeedAiResult(
                        proposal, List.of("Inclusion percentages sum to 95")));
        when(lineRepo.findByForecastIdOrderByInclusionPercentDesc(forecastId))
                .thenReturn(List.of());

        List<AiForecastStatus> capturedStatuses = new ArrayList<>();
        when(forecastRepo.save(any(FeedFormulationForecast.class))).thenAnswer(inv -> {
            FeedFormulationForecast f = inv.getArgument(0);
            capturedStatuses.add(f.getStatus());
            return f;
        });

        consumer.onRequest(event, 0, 0L);

        assertThat(capturedStatuses).containsExactly(
                AiForecastStatus.PROCESSING,
                AiForecastStatus.GENERATED);
    }
}