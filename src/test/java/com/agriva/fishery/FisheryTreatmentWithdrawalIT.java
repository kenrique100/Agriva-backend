package com.agriva.fishery;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.fishery.model.dto.request.HarvestRequest;
import com.agriva.fishery.model.dto.request.PondRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.request.TreatmentRequest;
import com.agriva.fishery.model.dto.request.VoidTreatmentRequest;
import com.agriva.fishery.model.dto.response.PondResponse;
import com.agriva.fishery.model.dto.response.TreatmentResponse;
import com.agriva.fishery.model.dto.response.WithdrawalResponse;
import com.agriva.fishery.model.enums.PondType;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.repository.TreatmentRepository;
import com.agriva.fishery.service.PondService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.fishery.service.TreatmentService;
import com.agriva.identity.models.dto.request.MasterRegisterRequest;
import com.agriva.identity.models.dto.response.AuthResponse;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.AuthService;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.HarvestDuringWithdrawalException;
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
class FisheryTreatmentWithdrawalIT {

    @Autowired PondService pondService;
    @Autowired PondStockService pondStockService;
    @Autowired TreatmentService treatmentService;
    @Autowired AuthService authService;
    @Autowired PondRepository pondRepo;
    @Autowired PondStockRepository stockRepo;
    @Autowired TreatmentRepository treatmentRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        treatmentRepo.deleteAll();
        stockRepo.deleteAll();
        pondRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("treat@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("Treatment Test Farm " + UUID.randomUUID());
        reg.setName("Treatment Master");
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
        userId = authRepository.findByEmail("treat@test.local").orElseThrow().getId();
    }

    @Test
    void treatmentResponse_computesWithdrawalEndsOnAndInWithdrawal() {
        PondResponse pond = pondWithStock("W1", "Tilapia", 1000L);
        TreatmentResponse t = recordTreatment(pond.getId(),
                "Oxytetracycline", LocalDate.now(), 7, null);

        assertThat(t.getWithdrawalEndsOn()).isEqualTo(LocalDate.now().plusDays(7));
        assertThat(t.isInWithdrawal()).isTrue();
        assertThat(t.isVoided()).isFalse();
    }

    @Test
    void treatmentResponse_zeroWithdrawalDays_marksNotInWithdrawal() {
        PondResponse pond = pondWithStock("W2", "Tilapia", 1000L);
        TreatmentResponse t = recordTreatment(pond.getId(),
                "Salt bath", LocalDate.now(), 0, null);

        assertThat(t.getWithdrawalEndsOn()).isNull();
        assertThat(t.isInWithdrawal()).isFalse();
    }

    @Test
    void voidTreatment_preservesRow_andRejectsSecondVoid() {
        PondResponse pond = pondWithStock("V", "Tilapia", 1000L);
        TreatmentResponse t = recordTreatment(pond.getId(),
                "Oxytetracycline", LocalDate.now(), 7, "Tilapia");

        VoidTreatmentRequest v = new VoidTreatmentRequest();
        v.setReason("Entered on wrong pond");
        TreatmentResponse voided = treatmentService.voidTreatment(
                pond.getId(), t.getId(), v, farmId, userId);
        assertThat(voided.isVoided()).isTrue();
        assertThat(voided.getVoidReason()).isEqualTo("Entered on wrong pond");

        // Row still exists.
        assertThat(treatmentRepo.findById(t.getId())).isPresent();
        assertThat(treatmentRepo.findById(t.getId()).orElseThrow().getVoidedAt()).isNotNull();

        // Second void rejected.
        assertThatThrownBy(() -> treatmentService.voidTreatment(
                pond.getId(), t.getId(), v, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already voided");
    }

    @Test
    void voidTreatment_requiresReasonOfSufficientLength() {
        PondResponse pond = pondWithStock("VR", "Tilapia", 1000L);
        TreatmentResponse t = recordTreatment(pond.getId(),
                "Oxytetracycline", LocalDate.now(), 7, null);

        VoidTreatmentRequest tooShort = new VoidTreatmentRequest();
        tooShort.setReason("bad");
        assertThatThrownBy(() -> treatmentService.voidTreatment(
                pond.getId(), t.getId(), tooShort, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("4-500");
    }

    @Test
    void getActiveWithdrawals_listsOnlyActive() {
        PondResponse pond = pondWithStock("W", "Tilapia", 1000L);
        recordTreatment(pond.getId(), "Oxytetracycline", LocalDate.now(), 7, "Tilapia");
        recordTreatment(pond.getId(), "Salt bath", LocalDate.now(), 0, null); // no withdrawal

        WithdrawalResponse resp = treatmentService.getActiveWithdrawals(pond.getId(), farmId);
        assertThat(resp.isInWithdrawal()).isTrue();
        assertThat(resp.getActiveCount()).isEqualTo(1);
        assertThat(resp.getEndsOn()).isEqualTo(LocalDate.now().plusDays(7));
    }

    @Test
    void getActiveWithdrawals_ignoresVoided() {
        PondResponse pond = pondWithStock("WV", "Tilapia", 1000L);
        TreatmentResponse t = recordTreatment(pond.getId(),
                "Oxytetracycline", LocalDate.now(), 7, "Tilapia");

        VoidTreatmentRequest v = new VoidTreatmentRequest();
        v.setReason("Wrong pond");
        treatmentService.voidTreatment(pond.getId(), t.getId(), v, farmId, userId);

        WithdrawalResponse resp = treatmentService.getActiveWithdrawals(pond.getId(), farmId);
        assertThat(resp.isInWithdrawal()).isFalse();
        assertThat(resp.getActiveCount()).isZero();
    }

    @Test
    void getActiveWithdrawals_expiredTreatmentNotActive() {
        PondResponse pond = pondWithStock("WE", "Tilapia", 1000L);
        // Recorded 10 days ago with 3-day withdrawal — already expired.
        recordTreatment(pond.getId(),
                "Old medication", LocalDate.now().minusDays(10), 3, "Tilapia");

        WithdrawalResponse resp = treatmentService.getActiveWithdrawals(pond.getId(), farmId);
        assertThat(resp.isInWithdrawal()).isFalse();
        assertThat(resp.getActiveCount()).isZero();
    }

    @Test
    void harvest_duringWithdrawal_rejected() {
        PondResponse pond = pondWithStock("HW1", "Tilapia", 1000L);
        recordTreatment(pond.getId(), "Oxytetracycline", LocalDate.now(), 7, "Tilapia");

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(100L);
        h.setHarvestedAt(LocalDate.now());

        assertThatThrownBy(() -> pondStockService.harvest(pond.getId(), h, farmId, userId))
                .isInstanceOf(HarvestDuringWithdrawalException.class);
    }

    @Test
    void harvest_duringWithdrawal_allowedWithOverride() {
        PondResponse pond = pondWithStock("HW2", "Tilapia", 1000L);
        recordTreatment(pond.getId(), "Oxytetracycline", LocalDate.now(), 7, "Tilapia");

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(100L);
        h.setHarvestedAt(LocalDate.now());
        h.setOverrideWithdrawal(true);
        h.setOverrideReason("Urgent market order, veterinarian approved");

        var saved = pondStockService.harvest(pond.getId(), h, farmId, userId);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.isOverrideWithdrawal()).isTrue();
    }

    @Test
    void harvest_duringWithdrawal_overrideRequiresReason() {
        PondResponse pond = pondWithStock("HW3", "Tilapia", 1000L);
        recordTreatment(pond.getId(), "Oxytetracycline", LocalDate.now(), 7, "Tilapia");

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(100L);
        h.setHarvestedAt(LocalDate.now());
        h.setOverrideWithdrawal(true);
        // no overrideReason

        assertThatThrownBy(() -> pondStockService.harvest(pond.getId(), h, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("overrideReason");
    }

    @Test
    void harvest_differentSpecies_notBlockedBySpeciesScopedTreatment() {
        PondResponse pond = createPond("Mixed");
        seedStock(pond.getId(), "Tilapia", 500L);
        seedStock(pond.getId(), "Catfish", 500L);

        recordTreatment(pond.getId(), "Oxytetracycline", LocalDate.now(), 7, "Catfish");

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(100L);
        h.setHarvestedAt(LocalDate.now());

        // Catfish withdrawal does not block Tilapia harvest.
        var saved = pondStockService.harvest(pond.getId(), h, farmId, userId);
        assertThat(saved.getId()).isNotNull();
    }

    @Test
    void harvest_wholePondTreatment_blocksAllSpecies() {
        PondResponse pond = createPond("Mixed2");
        seedStock(pond.getId(), "Tilapia", 500L);
        seedStock(pond.getId(), "Catfish", 500L);

        // species=null → whole pond.
        recordTreatment(pond.getId(), "Pond-wide treatment", LocalDate.now(), 5, null);

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(100L);
        h.setHarvestedAt(LocalDate.now());

        assertThatThrownBy(() -> pondStockService.harvest(pond.getId(), h, farmId, userId))
                .isInstanceOf(HarvestDuringWithdrawalException.class);
    }

    @Test
    void harvest_afterWithdrawalEnds_allowed() {
        PondResponse pond = pondWithStock("HW4", "Tilapia", 1000L);
        // Recorded 10 days ago with 5-day withdrawal — ends 5 days ago.
        recordTreatment(pond.getId(),
                "Old medication", LocalDate.now().minusDays(10), 5, "Tilapia");

        HarvestRequest h = new HarvestRequest();
        h.setSpecies("Tilapia");
        h.setQuantity(100L);
        h.setHarvestedAt(LocalDate.now());

        var saved = pondStockService.harvest(pond.getId(), h, farmId, userId);
        assertThat(saved.getId()).isNotNull();
    }

    private PondResponse pondWithStock(String name, String species, long qty) {
        PondResponse pond = createPond(name);
        seedStock(pond.getId(), species, qty);
        return pond;
    }

    private PondResponse createPond(String name) {
        PondRequest r = new PondRequest();
        r.setName(name);
        r.setPondType(PondType.EARTHEN);
        return pondService.createPond(r, farmId, userId);
    }

    private void seedStock(UUID pondId, String species, long qty) {
        PondStockRequest s = new PondStockRequest();
        s.setSpecies(species);
        s.setQuantity(qty);
        s.setAverageWeightG(new BigDecimal("100.00"));
        pondStockService.addStock(pondId, s, farmId, userId);
    }

    private TreatmentResponse recordTreatment(UUID pondId, String medication,
                                              LocalDate administeredAt, int withdrawalDays,
                                              String species) {
        TreatmentRequest req = new TreatmentRequest();
        req.setMedicationName(medication);
        req.setSpecies(species);
        req.setDosage(new BigDecimal("10.0"));
        req.setDosageUnit("mg/L");
        req.setAdministeredAt(administeredAt);
        req.setWithdrawalDays(withdrawalDays);
        return treatmentService.record(pondId, req, farmId, userId);
    }
}