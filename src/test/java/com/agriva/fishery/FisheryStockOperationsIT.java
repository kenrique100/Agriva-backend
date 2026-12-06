package com.agriva.fishery;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.fishery.model.dto.request.AdjustStockRequest;
import com.agriva.fishery.model.dto.request.HarvestRequest;
import com.agriva.fishery.model.dto.request.MortalityRequest;
import com.agriva.fishery.model.dto.request.PondRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.request.TransferRequest;
import com.agriva.fishery.model.dto.request.VoidMortalityRequest;
import com.agriva.fishery.model.dto.response.PondResponse;
import com.agriva.fishery.model.dto.response.PondStockResponse;
import com.agriva.fishery.model.enums.PondType;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.service.MortalityService;
import com.agriva.fishery.service.PondService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.identity.models.dto.request.MasterRegisterRequest;
import com.agriva.identity.models.dto.response.AuthResponse;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.AuthService;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.InsufficientPondStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class FisheryStockOperationsIT {

    @Autowired PondService pondService;
    @Autowired PondStockService pondStockService;
    @Autowired MortalityService mortalityService;
    @Autowired AuthService authService;
    @Autowired PondRepository pondRepo;
    @Autowired PondStockRepository stockRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        stockRepo.deleteAll();
        pondRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("ops@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("Ops Test Farm " + UUID.randomUUID());
        reg.setName("Ops Master");
        reg.setGender(Gender.MALE);
        reg.setDateOfBirth(LocalDate.now().minusYears(35));
        reg.setPhoneNumber("+237600000000");
        reg.setCountry("Cameroon");
        reg.setState("Centre");
        reg.setCity("Yaoundé");
        reg.setAddress("Rue 1");
        reg.setPostalCode("00000");
        reg.setCurrency("XAF");
        reg.setUserAgreement(true);
        AuthResponse master = authService.registerMaster(reg);
        farmId = master.getFarmId();
        userId = authRepository.findByEmail("ops@test.local").orElseThrow().getId();
    }

    @Test
    void harvest_decrementsStock_andRecordsRow() {
        PondResponse pond = createPondWithStock("North", "Tilapia", 1000L);

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(200L);
        h.setTotalWeightKg(new BigDecimal("75.500"));
        h.setHarvestedAt(LocalDate.now());
        h.setBuyer("Marché Central");
        var saved = pondStockService.harvest(pond.getId(), h, farmId, userId);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getBuyer()).isEqualTo("Marché Central");

        var stock = stockRepo.findByPondIdAndSpecies(pond.getId(), "Tilapia").orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(800L);
    }

    @Test
    void harvest_exceedingStock_rejected() {
        PondResponse pond = createPondWithStock("North", "Tilapia", 100L);

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(500L);
        h.setHarvestedAt(LocalDate.now());

        assertThatThrownBy(() -> pondStockService.harvest(pond.getId(), h, farmId, userId))
                .isInstanceOf(InsufficientPondStockException.class);
    }

    @Test
    void harvest_beforeStockingDate_rejected() {
        PondResponse pond = createPondWithStock("North", "Tilapia", 1000L);

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(10L);
        h.setHarvestedAt(LocalDate.now().minusMonths(6)); // before stocking

        assertThatThrownBy(() -> pondStockService.harvest(pond.getId(), h, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cannot precede");
    }

    @Test
    void transfer_movesStockBetweenPonds_atomically() {
        PondResponse from = createPond("From");
        PondResponse to   = createPond("To");
        seedStock(from.getId(), "Tilapia", 1000L, new BigDecimal("100.00"));
        seedStock(to.getId(), "Tilapia", 500L, new BigDecimal("200.00"));

        TransferRequest req = new TransferRequest();
        req.setToPondId(to.getId());
        req.setSpecies("Tilapia");
        req.setQuantity(400L);
        req.setOccurredOn(LocalDate.now());

        var result = pondStockService.transfer(from.getId(), req, farmId, userId);

        assertThat(result.getFromStock().getQuantity()).isEqualTo(600L);
        assertThat(result.getToStock().getQuantity()).isEqualTo(900L);
        // Weighted avg: (500*200 + 400*100) / 900 = 155.56
        assertThat(result.getToStock().getAverageWeightG()).isEqualByComparingTo("155.56");
    }

    @Test
    void transfer_toSamePond_rejected() {
        PondResponse pond = createPondWithStock("Same", "Tilapia", 100L);

        TransferRequest req = new TransferRequest();
        req.setToPondId(pond.getId());
        req.setSpecies("Tilapia");
        req.setQuantity(10L);
        req.setOccurredOn(LocalDate.now());

        assertThatThrownBy(() -> pondStockService.transfer(pond.getId(), req, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("same pond");
    }

    @Test
    void adjust_byDelta_correctsStock_andRequiresReason() {
        PondResponse pond = createPondWithStock("Adjust", "Tilapia", 1000L);

        AdjustStockRequest req = new AdjustStockRequest();
        req.setSpecies("Tilapia");
        req.setDeltaQuantity(-50L);
        req.setReason("Physical recount");

        var saved = pondStockService.adjust(pond.getId(), req, farmId, userId);
        assertThat(saved.getQuantity()).isEqualTo(950L);

        AdjustStockRequest noReason = new AdjustStockRequest();
        noReason.setSpecies("Tilapia");
        noReason.setDeltaQuantity(10L);
        noReason.setReason("abc");

        assertThatThrownBy(() -> pondStockService.adjust(pond.getId(), noReason, farmId, userId))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void adjust_negativeResult_rejected() {
        PondResponse pond = createPondWithStock("Neg", "Tilapia", 100L);

        AdjustStockRequest req = new AdjustStockRequest();
        req.setSpecies("Tilapia");
        req.setDeltaQuantity(-500L);
        req.setReason("Impossible");

        assertThatThrownBy(() -> pondStockService.adjust(pond.getId(), req, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void voidMortality_restoresStock_andRejectsSecondVoid() {
        PondResponse pond = createPondWithStock("Void", "Tilapia", 1000L);

        MortalityRequest m = new MortalityRequest();
        m.setSpecies("Tilapia");
        m.setQuantity(100L);
        m.setRecordedAt(LocalDate.now());
        var mSaved = mortalityService.record(pond.getId(), m, farmId, userId);

        var stock = stockRepo.findByPondIdAndSpecies(pond.getId(), "Tilapia").orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(900L);

        VoidMortalityRequest v = new VoidMortalityRequest();
        v.setReason("Wrong species recorded");
        mortalityService.voidMortality(pond.getId(), mSaved.getId(), v, farmId, userId);

        stock = stockRepo.findByPondIdAndSpecies(pond.getId(), "Tilapia").orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(1000L);

        assertThatThrownBy(() -> mortalityService.voidMortality(
                pond.getId(), mSaved.getId(), v, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already voided");
    }

    private PondResponse createPond(String name) {
        PondRequest r = new PondRequest();
        r.setName(name);
        r.setPondType(PondType.EARTHEN);
        return pondService.createPond(r, farmId, userId);
    }

    private PondResponse createPondWithStock(String name, String species, long qty) {
        PondResponse pond = createPond(name);
        seedStock(pond.getId(), species, qty, new BigDecimal("100.00"));
        return pond;
    }

    private PondStockResponse seedStock(UUID pondId, String species, long qty, BigDecimal avg) {
        PondStockRequest s = new PondStockRequest();
        s.setSpecies(species);
        s.setQuantity(qty);
        s.setAverageWeightG(avg);
        return pondStockService.addStock(pondId, s, farmId, userId).stock();
    }
}