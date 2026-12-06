package com.agriva.fishery;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.fishery.model.dto.request.MortalityRequest;
import com.agriva.fishery.model.dto.request.PondRequest;
import com.agriva.fishery.model.dto.request.PondStatusRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.response.PondResponse;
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
import com.agriva.shared.exception.InactivePondException;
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
class FisheryPondLifecycleIT {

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
        reg.setEmail("lifecycle@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("Lifecycle Farm " + UUID.randomUUID());
        reg.setName("Lifecycle Master");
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
        userId = authRepository.findByEmail("lifecycle@test.local").orElseThrow().getId();
    }

    @Test
    void setStatus_deactivateRequiresReason() {
        PondResponse pond = createPond("Toggle");

        PondStatusRequest noReason = new PondStatusRequest();
        noReason.setActive(false);

        assertThatThrownBy(() -> pondService.setStatus(pond.getId(), noReason, farmId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Reason");

        PondStatusRequest withReason = new PondStatusRequest();
        withReason.setActive(false);
        withReason.setReason("Fallow for maintenance");
        var updated = pondService.setStatus(pond.getId(), withReason, farmId);
        assertThat(updated.isActive()).isFalse();
    }

    @Test
    void inactivePond_rejectsStocking() {
        PondResponse pond = createPond("Fallow");

        PondStatusRequest off = new PondStatusRequest();
        off.setActive(false);
        off.setReason("Winter rest");
        pondService.setStatus(pond.getId(), off, farmId);

        PondStockRequest s = new PondStockRequest();
        s.setSpecies("Tilapia");
        s.setQuantity(100L);

        assertThatThrownBy(() -> pondStockService.addStock(pond.getId(), s, farmId, userId))
                .isInstanceOf(InactivePondException.class);
    }

    @Test
    void inactivePond_rejectsMortality() {
        PondResponse pond = createPond("Fallow");
        PondStockRequest s = new PondStockRequest();
        s.setSpecies("Tilapia");
        s.setQuantity(100L);
        pondStockService.addStock(pond.getId(), s, farmId, userId);

        PondStatusRequest off = new PondStatusRequest();
        off.setActive(false);
        off.setReason("Winter rest");
        pondService.setStatus(pond.getId(), off, farmId);

        MortalityRequest m = new MortalityRequest();
        m.setSpecies("Tilapia");
        m.setQuantity(10L);
        m.setRecordedAt(LocalDate.now());

        assertThatThrownBy(() -> mortalityService.record(pond.getId(), m, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("inactive");
    }

    @Test
    void mortality_beforeStockingDate_rejected() {
        PondResponse pond = createPond("DateCheck");
        PondStockRequest s = new PondStockRequest();
        s.setSpecies("Tilapia");
        s.setQuantity(1000L);
        s.setAverageWeightG(new BigDecimal("100.00"));
        s.setStockedAt(LocalDate.now().minusDays(10));
        pondStockService.addStock(pond.getId(), s, farmId, userId);

        MortalityRequest m = new MortalityRequest();
        m.setSpecies("Tilapia");
        m.setQuantity(10L);
        m.setRecordedAt(LocalDate.now().minusDays(30)); // before stocking

        assertThatThrownBy(() -> mortalityService.record(pond.getId(), m, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cannot precede");
    }

    private PondResponse createPond(String name) {
        PondRequest r = new PondRequest();
        r.setName(name);
        r.setPondType(PondType.EARTHEN);
        return pondService.createPond(r, farmId, userId);
    }
}