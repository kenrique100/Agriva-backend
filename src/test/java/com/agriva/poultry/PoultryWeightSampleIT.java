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
import com.agriva.poultry.model.dto.request.WeightSampleRequest;
import com.agriva.poultry.model.dto.response.PoultryBatchResponse;
import com.agriva.poultry.model.dto.response.PoultryHouseResponse;
import com.agriva.poultry.model.dto.response.WeightSampleResponse;
import com.agriva.poultry.model.enums.PoultryGrowthStage;
import com.agriva.poultry.model.enums.PoultryProductionType;
import com.agriva.poultry.model.enums.PoultrySex;
import com.agriva.poultry.model.enums.PoultrySpecies;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryHouseRepository;
import com.agriva.poultry.repository.PoultryPopulationMovementRepository;
import com.agriva.poultry.repository.PoultryWeightSampleRepository;
import com.agriva.poultry.service.PoultryBatchService;
import com.agriva.poultry.service.PoultryHouseService;
import com.agriva.poultry.service.PoultryOperationsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PoultryWeightSampleIT {

    @Autowired PoultryHouseService houseService;
    @Autowired PoultryBatchService batchService;
    @Autowired PoultryOperationsService operationsService;
    @Autowired AuthService authService;

    @Autowired PoultryHouseRepository houseRepo;
    @Autowired PoultryBatchRepository batchRepo;
    @Autowired PoultryWeightSampleRepository weightRepo;
    @Autowired PoultryPopulationMovementRepository movementRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        movementRepo.deleteAll();
        weightRepo.deleteAll();
        batchRepo.deleteAll();
        houseRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("wt@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("WT Farm " + UUID.randomUUID());
        reg.setName("WT Master");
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
        userId = authRepository.findByEmail("wt@test.local").orElseThrow().getId();
    }

    @Test
    void record_arrivalSampleSeedsBaseline_andLaterUpdatesCurrent() {
        PoultryBatchResponse batch = seedBatch(500L);

        WeightSampleRequest arrival = new WeightSampleRequest();
        arrival.setAverageWeightG(new BigDecimal("40.00"));
        arrival.setSampleSize(20);
        arrival.setSampledAt(LocalDate.now());
        WeightSampleResponse saved = operationsService.recordWeightSample(
                batch.getId(), arrival, farmId, userId);

        assertThat(saved.getId()).isNotNull();

        PoultryBatchResponse reloaded = batchService.getBatch(batch.getId(), farmId);
        assertThat(reloaded.getInitialAvgWeightG()).isEqualByComparingTo("40.00");
        assertThat(reloaded.getAverageWeightG()).isEqualByComparingTo("40.00");

        assertThat(operationsService.listWeightSamples(
                batch.getId(), farmId, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
    }

    private PoultryBatchResponse seedBatch(long count) {
        PoultryHouseRequest hr = new PoultryHouseRequest();
        hr.setName("WT House " + UUID.randomUUID());
        hr.setCapacity(10_000);
        PoultryHouseResponse house = houseService.createHouse(hr, farmId, userId);

        PoultryBatchRequest br = new PoultryBatchRequest();
        br.setSpecies(PoultrySpecies.CHICKEN);
        br.setProductionType(PoultryProductionType.MEAT);
        br.setSex(PoultrySex.MIXED);
        br.setGrowthStage(PoultryGrowthStage.STARTER);
        br.setInitialCount(count);
        br.setArrivalDate(LocalDate.now());
        return batchService.createBatch(house.getId(), br, farmId, userId);
    }
}