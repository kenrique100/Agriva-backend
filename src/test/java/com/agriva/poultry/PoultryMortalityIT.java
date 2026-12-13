package com.agriva.poultry;

import com.agriva.TestcontainersConfiguration;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.identity.models.dto.request.MasterRegisterRequest;
import com.agriva.identity.models.dto.response.AuthResponse;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.identity.service.AuthService;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.poultry.model.dto.request.MortalityRecordRequest;
import com.agriva.poultry.model.dto.request.PoultryBatchRequest;
import com.agriva.poultry.model.dto.request.PoultryHouseRequest;
import com.agriva.poultry.model.dto.response.MortalityRecordResponse;
import com.agriva.poultry.model.dto.response.PoultryBatchResponse;
import com.agriva.poultry.model.dto.response.PoultryHouseResponse;
import com.agriva.poultry.model.enums.PoultryGrowthStage;
import com.agriva.poultry.model.enums.PoultryProductionType;
import com.agriva.poultry.model.enums.PoultrySex;
import com.agriva.poultry.model.enums.PoultrySpecies;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryHouseRepository;
import com.agriva.poultry.repository.PoultryMortalityRecordRepository;
import com.agriva.poultry.repository.PoultryPopulationMovementRepository;
import com.agriva.poultry.service.PoultryBatchService;
import com.agriva.poultry.service.PoultryHouseService;
import com.agriva.poultry.service.PoultryOperationsService;
import com.agriva.shared.exception.InsufficientPoultryStockException;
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
class PoultryMortalityIT {

    @Autowired PoultryHouseService houseService;
    @Autowired PoultryBatchService batchService;
    @Autowired PoultryOperationsService operationsService;
    @Autowired AuthService authService;

    @Autowired PoultryHouseRepository houseRepo;
    @Autowired PoultryBatchRepository batchRepo;
    @Autowired PoultryMortalityRecordRepository mortalityRepo;
    @Autowired PoultryPopulationMovementRepository movementRepo;
    @Autowired AuthRepository authRepository;
    @Autowired FarmRepository farmRepository;

    UUID farmId;
    UUID userId;

    @BeforeEach
    void setUp() {
        movementRepo.deleteAll();
        mortalityRepo.deleteAll();
        batchRepo.deleteAll();
        houseRepo.deleteAll();
        authRepository.deleteAll();
        farmRepository.deleteAll();

        MasterRegisterRequest reg = new MasterRegisterRequest();
        reg.setEmail("mort@test.local");
        reg.setPassword("MasterPass1!");
        reg.setFarmName("Mort Farm " + UUID.randomUUID());
        reg.setName("Mort Master");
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
        userId = authRepository.findByEmail("mort@test.local").orElseThrow().getId();
    }

    @Test
    void record_reducesCurrentCount_andWritesLedger() {
        PoultryBatchResponse batch = seedBatch(500L);

        MortalityRecordRequest req = new MortalityRecordRequest();
        req.setQuantity(12L);
        req.setRecordedAt(LocalDate.now());
        req.setSuspectedCause("Heat stress");

        MortalityRecordResponse resp = operationsService.recordMortality(
                batch.getId(), req, farmId, userId);

        assertThat(resp.getId()).isNotNull();
        assertThat(resp.getQuantity()).isEqualTo(12L);

        PoultryBatchResponse reloaded = batchService.getBatch(batch.getId(), farmId);
        assertThat(reloaded.getCurrentCount()).isEqualTo(488L);

        assertThat(operationsService.listMortality(
                batch.getId(), farmId, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
    }

    @Test
    void record_insufficientStock_throws() {
        PoultryBatchResponse batch = seedBatch(10L);

        MortalityRecordRequest req = new MortalityRecordRequest();
        req.setQuantity(50L);
        req.setRecordedAt(LocalDate.now());

        assertThatThrownBy(() ->
                operationsService.recordMortality(batch.getId(), req, farmId, userId))
                .isInstanceOf(InsufficientPoultryStockException.class);
    }

    private PoultryBatchResponse seedBatch(long count) {
        PoultryHouseRequest hr = new PoultryHouseRequest();
        hr.setName("Mort House " + UUID.randomUUID());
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