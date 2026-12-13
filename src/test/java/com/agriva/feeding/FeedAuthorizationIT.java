package com.agriva.feeding;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.security.FeedAuthorization;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.models.enums.Department;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FeedAuthorizationIT {

    @Autowired private FeedAuthorization authorization;
    @Autowired private PersonnelRepository personnelRepository;

    private AuthenticatedUser user(String role) {
        return new AuthenticatedUser(
                UUID.randomUUID(), UUID.randomUUID(),
                "user@agriva.test", "user", role, "jti-" + UUID.randomUUID());
    }

    @Test
    void masterAllowedForAllConsumerTypes() {
        AuthenticatedUser master = user("MASTER");
        assertThat(authorization.canRecordFeeding(master, ConsumerType.FISHERY)).isTrue();
        assertThat(authorization.canRecordFeeding(master, ConsumerType.POULTRY)).isTrue();
        assertThat(authorization.canRecordFeeding(master, ConsumerType.LIVESTOCK)).isTrue();
        assertThat(authorization.canRecordFeeding(master, ConsumerType.OTHER)).isTrue();
    }

    @Test
    void adminAllowedForAllConsumerTypes() {
        AuthenticatedUser admin = user("ADMIN");
        assertThat(authorization.canRecordFeeding(admin, ConsumerType.FISHERY)).isTrue();
        assertThat(authorization.canRecordFeeding(admin, ConsumerType.POULTRY)).isTrue();
    }

    @Test
    void subUserFisheryDepartmentCanFeedFisheryOnly() {
        AuthenticatedUser sub = user("SUB_USER");
        personnelRepository.save(Personnel.builder()
                .id(UUID.randomUUID())
                .userId(sub.userId())
                .farmId(sub.farmId())
                .name("Fishery Sub")
                .department(Department.FISHERY)
                .build());

        assertThat(authorization.canRecordFeeding(sub, ConsumerType.FISHERY)).isTrue();
        assertThat(authorization.canRecordFeeding(sub, ConsumerType.POULTRY)).isFalse();
        assertThat(authorization.canRecordFeeding(sub, ConsumerType.LIVESTOCK)).isFalse();
    }

    @Test
    void subUserWithoutPersonnelDenied() {
        AuthenticatedUser sub = user("SUB_USER");
        assertThat(authorization.canRecordFeeding(sub, ConsumerType.FISHERY)).isFalse();
    }

    @Test
    void subUserOtherConsumerTypeAlwaysDenied() {
        AuthenticatedUser sub = user("SUB_USER");
        personnelRepository.save(Personnel.builder()
                .id(UUID.randomUUID())
                .userId(sub.userId())
                .farmId(sub.farmId())
                .name("Fishery Sub")
                .department(Department.FISHERY)
                .build());

        assertThat(authorization.canRecordFeeding(sub, ConsumerType.OTHER)).isFalse();
    }
}