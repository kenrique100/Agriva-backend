package com.agriva.feeding;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.security.FeedAuthorization;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.models.enums.Department;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class FeedAuthorizationTest {

    private PersonnelRepository personnelRepository;
    private FeedAuthorization authorization;

    @BeforeEach
    void setUp() {
        personnelRepository = Mockito.mock(PersonnelRepository.class);
        authorization = new FeedAuthorization(personnelRepository);
    }

    private AuthenticatedUser user(String role) {
        return new AuthenticatedUser(
                UUID.randomUUID(), UUID.randomUUID(),
                "user@agriva.test", "user", role, "jti");
    }

    @Test
    void nullPrincipalDenied() {
        assertThat(authorization.canRecordFeeding(null, ConsumerType.FISHERY)).isFalse();
    }

    @Test
    void nullConsumerTypeDenied() {
        assertThat(authorization.canRecordFeeding(user("ADMIN"), null)).isFalse();
    }

    @Test
    void adminAlwaysAllowed() {
        AuthenticatedUser u = user("ADMIN");
        assertThat(authorization.canRecordFeeding(u, ConsumerType.FISHERY)).isTrue();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.POULTRY)).isTrue();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.LIVESTOCK)).isTrue();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.OTHER)).isTrue();
    }

    @Test
    void masterAlwaysAllowed() {
        AuthenticatedUser u = user("MASTER");
        assertThat(authorization.canRecordFeeding(u, ConsumerType.FISHERY)).isTrue();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.POULTRY)).isTrue();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.LIVESTOCK)).isTrue();
    }

    @Test
    void subUserFisheryDepartmentCanFeedFisheryOnly() {
        AuthenticatedUser u = user("SUB_USER");
        when(personnelRepository.findByUserIdLive(u.userId())).thenReturn(Optional.of(
                Personnel.builder().id(UUID.randomUUID()).userId(u.userId())
                        .farmId(u.farmId()).department(Department.FISHERY).build()));

        assertThat(authorization.canRecordFeeding(u, ConsumerType.FISHERY)).isTrue();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.POULTRY)).isFalse();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.LIVESTOCK)).isFalse();
        assertThat(authorization.canRecordFeeding(u, ConsumerType.OTHER)).isFalse();
    }

    @Test
    void subUserWithNoPersonnelRecordDenied() {
        AuthenticatedUser u = user("SUB_USER");
        when(personnelRepository.findByUserIdLive(u.userId())).thenReturn(Optional.empty());

        assertThat(authorization.canRecordFeeding(u, ConsumerType.FISHERY)).isFalse();
    }

    @Test
    void subUserOtherConsumerTypeAlwaysDenied() {
        AuthenticatedUser u = user("SUB_USER");
        when(personnelRepository.findByUserIdLive(u.userId())).thenReturn(Optional.of(
                Personnel.builder().id(UUID.randomUUID()).userId(u.userId())
                        .farmId(u.farmId()).department(Department.FISHERY).build()));

        assertThat(authorization.canRecordFeeding(u, ConsumerType.OTHER)).isFalse();
    }
}