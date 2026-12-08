package com.homesync.household.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doReturn;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.server.ResponseStatusException;

import com.homesync.household.entity.Household;
import com.homesync.household.entity.HouseholdMembership;
import com.homesync.household.entity.HouseholdRole;
import com.homesync.household.repository.HouseholdMembershipRepository;
import com.homesync.household.repository.HouseholdRepository;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class HouseholdMembershipServiceIntegrationTest {

    private final HouseholdMembershipService membershipService;
    private final HouseholdRepository householdRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final UserRepository userRepository;

    @MockitoSpyBean
    private HouseholdMembershipRepository membershipRepositorySpy;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private final List<UUID> createdHouseholdIds = new ArrayList<>();
    private final List<UUID> createdMembershipIds = new ArrayList<>();

    private User currentUser;

    @BeforeEach
    void setUp() {
        currentUser = createUser("Administrador");
        authenticateAs(currentUser);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();

        createdMembershipIds.forEach(membershipRepository::deleteById);
        createdHouseholdIds.forEach(householdRepository::deleteById);
        createdUserIds.forEach(userRepository::deleteById);
    }

    @Test
    void leaveHousehold_shouldRemoveMembership() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User member = createUser("Miembro");
        HouseholdMembership membership = createMembership(
                household.getId(),
                member.getId(),
                HouseholdRole.MEMBER);

        authenticateAs(member);

        // Act
        membershipService.leaveHousehold(household.getId());

        // Assert
        HouseholdMembership persisted = membershipRepository
                .findById(membership.getId())
                .orElseThrow();

        assertEquals("REMOVED", persisted.getStatus());
        assertNotNull(persisted.getRemovedAt());
    }

    @Test
    void leaveHousehold_shouldFailWhenUserIsOnlyAdmin() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.leaveHousehold(household.getId()));

        // Assert
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        HouseholdMembership membership = findMembership(
                household.getId(),
                currentUser.getId());

        assertEquals("ACTIVE", membership.getStatus());
        assertEquals(HouseholdRole.ADMIN, membership.getRole());
    }

    @Test
    void leaveHousehold_shouldAllowAdminToLeaveWhenAnotherAdminExists() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User anotherAdmin = createUser("Segundo administrador");
        createMembership(
                household.getId(),
                anotherAdmin.getId(),
                HouseholdRole.ADMIN);

        // Act
        membershipService.leaveHousehold(household.getId());

        // Assert
        HouseholdMembership formerAdmin = findMembership(
                household.getId(),
                currentUser.getId());

        HouseholdMembership remainingAdmin = findMembership(
                household.getId(),
                anotherAdmin.getId());

        assertEquals("REMOVED", formerAdmin.getStatus());
        assertEquals("ACTIVE", remainingAdmin.getStatus());
        assertEquals(HouseholdRole.ADMIN, remainingAdmin.getRole());
    }

    @Test
    void transferAdministration_shouldPromoteNewAdminAndDemoteCurrentAdmin() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User newAdmin = createUser("Nuevo administrador");
        createMembership(
                household.getId(),
                newAdmin.getId(),
                HouseholdRole.MEMBER);

        // Act
        membershipService.transferAdministration(
                household.getId(),
                newAdmin.getId());

        // Assert
        HouseholdMembership formerAdmin = findMembership(
                household.getId(),
                currentUser.getId());

        HouseholdMembership promotedMember = findMembership(
                household.getId(),
                newAdmin.getId());

        assertEquals(HouseholdRole.MEMBER, formerAdmin.getRole());
        assertEquals(HouseholdRole.ADMIN, promotedMember.getRole());
    }

    @Test
    void transferAdministration_shouldFailWhenCurrentUserIsNotAdmin() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User member = createUser("Miembro");
        createMembership(
                household.getId(),
                member.getId(),
                HouseholdRole.MEMBER);

        authenticateAs(member);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.transferAdministration(
                        household.getId(),
                        currentUser.getId()));

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void transferAdministration_shouldFailWhenTargetIsCurrentUser() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.transferAdministration(
                        household.getId(),
                        currentUser.getId()));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void transferAdministration_shouldFailWhenTargetIsNotMember() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User outsider = createUser("Usuario externo");

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.transferAdministration(
                        household.getId(),
                        outsider.getId()));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void transferAdministration_shouldRollbackWhenDemotionFails() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User newAdmin = createUser("Nuevo administrador");
        createMembership(
                household.getId(),
                newAdmin.getId(),
                HouseholdRole.MEMBER);

        // Simulamos que falla la segunda actualización:
        // el nuevo administrador no llega a provocar
        // que el administrador anterior pierda su rol.
        doReturn(0).when(membershipRepositorySpy).updateMemberRole(
                eq(household.getId()),
                eq(currentUser.getId()),
                eq(HouseholdRole.MEMBER),
                any(OffsetDateTime.class));

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.transferAdministration(
                        household.getId(),
                        newAdmin.getId()));

        // Assert
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        // Comprobamos el estado real persistido después del rollback.
        HouseholdMembership formerAdmin = findMembership(
                household.getId(),
                currentUser.getId());

        HouseholdMembership newAdminMembership = findMembership(
                household.getId(),
                newAdmin.getId());

        assertEquals(HouseholdRole.ADMIN, formerAdmin.getRole());
        assertEquals(HouseholdRole.MEMBER, newAdminMembership.getRole());
    }

    private Household createHouseholdWithAdmin(User admin) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        Household household = householdRepository.save(new Household(
                UUID.randomUUID(),
                "Hogar de pruebas",
                "Europe/Madrid",
                admin.getId(),
                now,
                now));

        createdHouseholdIds.add(household.getId());

        createMembership(
                household.getId(),
                admin.getId(),
                HouseholdRole.ADMIN);

        return household;
    }

    private HouseholdMembership createMembership(
            UUID householdId,
            UUID userId,
            HouseholdRole role) {

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        HouseholdMembership membership = membershipRepository.save(
                new HouseholdMembership(
                        UUID.randomUUID(),
                        householdId,
                        userId,
                        role,
                        now,
                        now,
                        now));

        createdMembershipIds.add(membership.getId());

        return membership;
    }

    private User createUser(String displayName) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String email = UUID.randomUUID() + "@homesync.test";

        User user = userRepository.save(new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                "test-password-hash",
                displayName,
                UserStatus.ACTIVE,
                now,
                now));

        createdUserIds.add(user.getId());

        return user;
    }

    private HouseholdMembership findMembership(
            UUID householdId,
            UUID userId) {

        return membershipRepository
                .findByHouseholdIdAndUserIdAndStatus(
                        householdId,
                        userId,
                        "ACTIVE")
                .orElseGet(() -> membershipRepository.findByHouseholdIdAndStatus(
                        householdId,
                        "REMOVED").stream()
                        .filter(m -> m.getUserId().equals(userId))
                        .findFirst()
                        .orElseThrow());
    }

    private void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of()));
    }

}
