package com.agriva.fishery;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.fishery.model.dto.request.PondRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.response.PondResponse;
import com.agriva.fishery.model.dto.response.PondStockResponse;
import com.agriva.fishery.model.enums.PondType;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockMovementRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.service.PondService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.identity.models.dto.request.MasterRegisterRequest;
import com.agriva.identity.models.dto.response.AuthResponse;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.AuthService;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.shared.exception.OptimisticLockException;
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
class FisheryStockIntegrityIT {

    @Autowired PondService pondService;
    @Autowired PondStockService pondStockService;
    @Autowired AuthService authService;
    @Autowired PondRepository pondRepo;
    @Autowired PondStockRepository stockRepo;
    @Autowired PondStockMovementRepository movementRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        movementRepo.deleteAll();
        stockRepo.deleteAll();
        pondRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("stock@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("Stock Integrity Farm " + UUID.randomUUID());
        reg.setName("Stock Master");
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
        userId = authRepository.findByEmail("stock@test.local").orElseThrow().getId();
    }

    @Test
    void addStock_sameSpeciesTwice_mergesQuantityAndWeightedAverage() {
        PondResponse pond = createPond("North");

        PondStockRequest first = stockRequest("Tilapia", 3000L, new BigDecimal("100.00"));
        PondStockRequest second = stockRequest("Tilapia", 2000L, new BigDecimal("200.00"));

        PondStockResponse afterFirst = pondStockService.addStock(
                pond.getId(), first, farmId, userId).stock();
        var secondResult = pondStockService.addStock(
                pond.getId(), second, farmId, userId);
        PondStockResponse afterSecond = secondResult.stock();

        assertThat(afterFirst.getId()).isEqualTo(afterSecond.getId());
        assertThat(afterSecond.getQuantity()).isEqualTo(5000L);
        // (3000*100 + 2000*200) / 5000 = 140.00
        assertThat(afterSecond.getAverageWeightG()).isEqualByComparingTo("140.00");

        // Only one stock row exists
        assertThat(stockRepo.findByPondId(pond.getId())).hasSize(1);

        // Two STOCKING movements recorded
        var movements = movementRepo.findAllByPondAndSpecies(pond.getId(), "Tilapia");
        assertThat(movements).hasSize(2);
        assertThat(movements).allMatch(m -> m.getQuantityDelta() > 0);
    }

    @Test
    void addStock_caseInsensitiveSpecies_matchesExistingRow() {
        PondResponse pond = createPond("South");
        pondStockService.addStock(pond.getId(),
                stockRequest("Tilapia", 1000L, new BigDecimal("50.00")), farmId, userId);

        var result = pondStockService.addStock(pond.getId(),
                stockRequest("TILAPIA", 500L, new BigDecimal("60.00")), farmId, userId);

        assertThat(result.created()).isFalse();
        assertThat(result.stock().getQuantity()).isEqualTo(1500L);
        assertThat(stockRepo.findByPondId(pond.getId())).hasSize(1);
    }

    @Test
    void addStock_whitespaceSpecies_matchesExistingRow() {
        PondResponse pond = createPond("West");
        pondStockService.addStock(pond.getId(),
                stockRequest("Tilapia", 1000L, null), farmId, userId);

        var result = pondStockService.addStock(pond.getId(),
                stockRequest("  Tilapia  ", 500L, null), farmId, userId);

        assertThat(result.created()).isFalse();
        assertThat(result.stock().getQuantity()).isEqualTo(1500L);
    }

    @Test
    void updatePond_staleExpectedVersion_rejectedWithOptimisticLock() {
        PondResponse pond = createPond("Centre");
        Long staleVersion = pond.getVersion();

        // Simulate an external edit by updating the pond once.
        PondRequest another = pondRequest("Centre Updated");
        pondService.updatePond(pond.getId(), another, farmId);

        PondRequest conflicting = pondRequest("Centre Attempt");
        conflicting.setExpectedVersion(staleVersion); // no longer valid

        assertThatThrownBy(() -> pondService.updatePond(pond.getId(), conflicting, farmId))
                .isInstanceOf(OptimisticLockException.class);
    }

    @Test
    void biomassKg_computedWhenWeightAndQuantityPresent() {
        PondResponse pond = createPond("Biomass");
        PondStockResponse row = pondStockService.addStock(pond.getId(),
                stockRequest("Tilapia", 1000L, new BigDecimal("150.00")), farmId, userId).stock();

        // 1000 fish * 150 g = 150,000 g = 150 kg
        assertThat(row.getBiomassKg()).isEqualByComparingTo("150.0000");
    }

    private PondResponse createPond(String name) {
        PondRequest r = pondRequest(name);
        return pondService.createPond(r, farmId, userId);
    }

    private PondRequest pondRequest(String name) {
        PondRequest r = new PondRequest();
        r.setName(name);
        r.setPondType(PondType.EARTHEN);
        r.setLocation("Sector A");
        r.setSurfaceAreaM2(new BigDecimal("120.00"));
        r.setDepthM(new BigDecimal("1.50"));
        return r;
    }

    private PondStockRequest stockRequest(String species, Long qty, BigDecimal avgWeightG) {
        PondStockRequest r = new PondStockRequest();
        r.setSpecies(species);
        r.setQuantity(qty);
        r.setAverageWeightG(avgWeightG);
        return r;
    }
}