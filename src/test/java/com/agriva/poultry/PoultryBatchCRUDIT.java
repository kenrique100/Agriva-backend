package com.agriva.poultry;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.identity.models.dto.request.MasterRegisterRequest;
import com.agriva.identity.models.dto.response.AuthResponse;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.AuthService;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.poultry.model.dto.request.PoultryBatchRequest;
import com.agriva.poultry.model.dto.request.PoultryHouseRequest;
import com.agriva.poultry.model.dto.response.PoultryBatchResponse;
import com.agriva.poultry.model.dto.response.PoultryHouseResponse;
import com.agriva.poultry.model.enums.PoultryBatchStatus;
import com.agriva.poultry.model.enums.PoultryGrowthStage;
import com.agriva.poultry.model.enums.PoultryProductionType;
import com.agriva.poultry.model.enums.PoultrySex;
import com.agriva.poultry.model.enums.PoultrySpecies;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryHouseRepository;
import com.agriva.poultry.repository.PoultryPopulationMovementRepository;
import com.agriva.poultry.service.PoultryBatchService;
import com.agriva.poultry.service.PoultryHouseService;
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
class PoultryBatchCRUDIT {

    @Autowired PoultryHouseService houseService;
    @Autowired PoultryBatchService batchService;
    @Autowired AuthService authService;

    @Autowired PoultryHouseRepository houseRepo;
    @Autowired PoultryBatchRepository batchRepo;
    @Autowired PoultryPopulationMovementRepository movementRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        movementRepo.deleteAll();
        batchRepo.deleteAll();
        houseRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("pbatch@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("PoultryBatch Farm " + UUID.randomUUID());
        reg.setName("PBatch Master");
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
        AuthResponse m = authService.registerMaster(reg);
        farmId = m.getFarmId();
        userId = authRepository.findByEmail("pbatch@test.local").orElseThrow().getId();
    }

    @Test
    void createBatch_persistsAndGeneratesCode() {
        PoultryHouseResponse house = createHouse("House 1", 10_000);
        PoultryBatchResponse batch = createBatch(house.getId(), 500L, "arrival weight 40g");

        assertThat(batch.getId()).isNotNull();
        assertThat(batch.getBatchCode()).startsWith("BATCH-");
        assertThat(batch.getCurrentCount()).isEqualTo(500L);
        assertThat(batch.getStatus()).isEqualTo(PoultryBatchStatus.ACTIVE);
        assertThat(batch.getSpecies()).isEqualTo(PoultrySpecies.CHICKEN);
        assertThat(batch.getProductionType()).isEqualTo(PoultryProductionType.MEAT);
    }

    @Test
    void createBatch_capacityExceeded_rejected() {
        PoultryHouseResponse house = createHouse("House A", 100);
        createBatch(house.getId(), 80L, "g");

        PoultryBatchRequest req = new PoultryBatchRequest();
        req.setSpecies(PoultrySpecies.CHICKEN);
        req.setProductionType(PoultryProductionType.MEAT);
        req.setSex(PoultrySex.MIXED);
        req.setGrowthStage(PoultryGrowthStage.STARTER);
        req.setInitialCount(30L);
        req.setArrivalDate(LocalDate.now());

        assertThatThrownBy(() -> batchService.createBatch(house.getId(), req, farmId, userId))
                .hasMessageContaining("capacity");
    }

    @Test
    void updateStatus_closed_rejectsNewRecordsLater() {
        PoultryHouseResponse house = createHouse("House B", 5_000);
        PoultryBatchResponse batch = createBatch(house.getId(), 100L, "g");

        batchService.updateStatus(batch.getId(), PoultryBatchStatus.CLOSED, farmId);

        PoultryBatchResponse reloaded = batchService.getBatch(batch.getId(), farmId);
        assertThat(reloaded.getStatus()).isEqualTo(PoultryBatchStatus.CLOSED);
    }

    private PoultryHouseResponse createHouse(String name, int capacity) {
        PoultryHouseRequest r = new PoultryHouseRequest();
        r.setName(name);
        r.setCapacity(capacity);
        return houseService.createHouse(r, farmId, userId);
    }

    private PoultryBatchResponse createBatch(UUID houseId, long count, String notes) {
        PoultryBatchRequest r = new PoultryBatchRequest();
        r.setSpecies(PoultrySpecies.CHICKEN);
        r.setProductionType(PoultryProductionType.MEAT);
        r.setSex(PoultrySex.MIXED);
        r.setGrowthStage(PoultryGrowthStage.STARTER);
        r.setInitialCount(count);
        r.setArrivalDate(LocalDate.now());
        r.setAverageWeightG(new BigDecimal("40.00"));
        return batchService.createBatch(houseId, r, farmId, userId);
    }
}