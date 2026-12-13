package com.agriva.poultry;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.identity.models.dto.request.MasterRegisterRequest;
import com.agriva.identity.models.dto.response.AuthResponse;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.AuthService;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.poultry.model.dto.request.EggRecordRequest;
import com.agriva.poultry.model.dto.request.PoultryBatchRequest;
import com.agriva.poultry.model.dto.request.PoultryHouseRequest;
import com.agriva.poultry.model.dto.response.EggRecordResponse;
import com.agriva.poultry.model.dto.response.PoultryBatchResponse;
import com.agriva.poultry.model.dto.response.PoultryHouseResponse;
import com.agriva.poultry.model.enums.PoultryGrowthStage;
import com.agriva.poultry.model.enums.PoultryProductionType;
import com.agriva.poultry.model.enums.PoultrySex;
import com.agriva.poultry.model.enums.PoultrySpecies;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryEggRecordRepository;
import com.agriva.poultry.repository.PoultryHouseRepository;
import com.agriva.poultry.repository.PoultryPopulationMovementRepository;
import com.agriva.poultry.service.PoultryBatchService;
import com.agriva.poultry.service.PoultryHouseService;
import com.agriva.poultry.service.PoultryOperationsService;
import com.agriva.shared.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PoultryEggRecordIT {

    @Autowired PoultryHouseService houseService;
    @Autowired PoultryBatchService batchService;
    @Autowired PoultryOperationsService operationsService;
    @Autowired AuthService authService;

    @Autowired PoultryHouseRepository houseRepo;
    @Autowired PoultryBatchRepository batchRepo;
    @Autowired PoultryEggRecordRepository eggRepo;
    @Autowired PoultryPopulationMovementRepository movementRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        movementRepo.deleteAll();
        eggRepo.deleteAll();
        batchRepo.deleteAll();
        houseRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("egg@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("Egg Farm " + UUID.randomUUID());
        reg.setName("Egg Master");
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
        userId = authRepository.findByEmail("egg@test.local").orElseThrow().getId();
    }

    @Test
    void record_layerBatch_succeeds() {
        PoultryBatchResponse batch = seedBatch(PoultryProductionType.EGG, PoultrySex.FEMALE);

        EggRecordRequest req = new EggRecordRequest();
        req.setEggsCollected(200);
        req.setBrokenEggs(3);
        req.setRecordedAt(LocalDate.now());

        EggRecordResponse resp = operationsService.recordEggProduction(
                batch.getId(), req, farmId, userId);

        assertThat(resp.getId()).isNotNull();
        assertThat(resp.getEggsCollected()).isEqualTo(200);
        assertThat(resp.getBrokenEggs()).isEqualTo(3);

        assertThat(operationsService.listEggRecords(
                batch.getId(), farmId, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
    }

    @Test
    void record_meatBatch_rejected() {
        PoultryBatchResponse batch = seedBatch(PoultryProductionType.MEAT, PoultrySex.MIXED);

        EggRecordRequest req = new EggRecordRequest();
        req.setEggsCollected(100);
        req.setRecordedAt(LocalDate.now());

        assertThatThrownBy(() ->
                operationsService.recordEggProduction(batch.getId(), req, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("egg");
    }

    @Test
    void record_maleBatch_rejected() {
        PoultryBatchResponse batch = seedBatch(PoultryProductionType.EGG, PoultrySex.MALE);

        EggRecordRequest req = new EggRecordRequest();
        req.setEggsCollected(100);
        req.setRecordedAt(LocalDate.now());

        assertThatThrownBy(() ->
                operationsService.recordEggProduction(batch.getId(), req, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("MALE");
    }

    private PoultryBatchResponse seedBatch(PoultryProductionType type, PoultrySex sex) {
        PoultryHouseRequest hr = new PoultryHouseRequest();
        hr.setName("Egg House " + UUID.randomUUID());
        hr.setCapacity(5_000);
        PoultryHouseResponse house = houseService.createHouse(hr, farmId, userId);

        PoultryBatchRequest br = new PoultryBatchRequest();
        br.setSpecies(PoultrySpecies.CHICKEN);
        br.setProductionType(type);
        br.setSex(sex);
        br.setGrowthStage(PoultryGrowthStage.LAYER);
        br.setInitialCount(500L);
        br.setArrivalDate(LocalDate.now());
        return batchService.createBatch(house.getId(), br, farmId, userId);
    }
}