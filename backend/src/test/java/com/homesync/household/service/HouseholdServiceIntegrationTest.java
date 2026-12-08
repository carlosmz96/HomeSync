package com.homesync.household.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;

import com.homesync.household.entity.Household;
import com.homesync.household.entity.HouseholdMembership;
import com.homesync.household.entity.HouseholdRole;
import com.homesync.household.repository.HouseholdMembershipRepository;
import com.homesync.household.repository.HouseholdRepository;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class HouseholdServiceIntegrationTest {

    private final HouseholdService householdService;
    private final HouseholdRepository householdRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final UserRepository userRepository;

    private User currentUser;

    @BeforeEach
    void setUp() {
        currentUser = createUser();
        authenticateAs(currentUser);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createHousehold_shouldPersistHouseholdAndAssignAdminRole() {
        // Act
        Household household = householdService.createHousehold("Mi hogar");

        // Assert: household persistence
        Household savedHousehold = householdRepository
                .findById(household.getId())
                .orElseThrow();

        assertEquals("Mi hogar", savedHousehold.getName());
        assertEquals(currentUser.getId(), savedHousehold.getCreatedBy());

        // Assert: creator membership
        HouseholdMembership membership = membershipRepository
                .findByHouseholdIdAndUserIdAndStatus(
                        household.getId(),
                        currentUser.getId(),
                        "ACTIVE")
                .orElseThrow();

        assertEquals(HouseholdRole.ADMIN, membership.getRole());
    }

    @Test
    void getCurrentUserHouseholds_shouldReturnOnlyUsersActiveHouseholds() {
        // Arrange
        Household ownHousehold = householdService.createHousehold("Mi hogar");

        User anotherUser = createUser();
        authenticateAs(anotherUser);

        Household anotherHousehold = householdService.createHousehold("Otro hogar");

        authenticateAs(currentUser);

        // Act
        List<Household> households = householdService.getCurrentUserHouseholds();

        // Assert
        assertEquals(1, households.size());
        assertEquals(ownHousehold.getId(), households.getFirst().getId());

        assertFalse(households.stream()
                .anyMatch(h -> h.getId().equals(anotherHousehold.getId())));
    }

    @Test
    void getHouseholdById_shouldReturnHouseholdWhenUserIsMember() {
        // Arrange
        Household household = householdService.createHousehold("Mi hogar");

        // Act
        Household result = householdService.getHouseholdById(household.getId());

        // Assert
        assertEquals(household.getId(), result.getId());
        assertEquals("Mi hogar", result.getName());
    }

    @Test
    void getHouseholdById_shouldThrowNotFoundWhenUserIsNotMember() {
        // Arrange
        Household household = householdService.createHousehold("Mi hogar");

        User anotherUser = createUser();
        authenticateAs(anotherUser);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> householdService.getHouseholdById(household.getId()));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void updateHouseholdName_shouldUpdateNameWhenUserIsAdmin() {
        // Arrange
        Household household = householdService.createHousehold("Nombre antiguo");

        // Act
        Household updated = householdService.updateHouseholdName(
                household.getId(),
                "Nombre nuevo");

        // Assert
        assertEquals("Nombre nuevo", updated.getName());

        Household persisted = householdRepository
                .findById(household.getId())
                .orElseThrow();

        assertEquals("Nombre nuevo", persisted.getName());
    }

    @Test
    void updateHouseholdName_shouldThrowNotFoundWhenUserIsNotAdmin() {
        // Arrange
        Household household = householdService.createHousehold("Mi hogar");

        User anotherUser = createUser();

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        membershipRepository.save(new HouseholdMembership(
                UUID.randomUUID(),
                household.getId(),
                anotherUser.getId(),
                HouseholdRole.MEMBER,
                now,
                now,
                now));

        authenticateAs(anotherUser);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> householdService.updateHouseholdName(
                        household.getId(),
                        "Nombre modificado"));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        Household persisted = householdRepository
                .findById(household.getId())
                .orElseThrow();

        assertEquals("Mi hogar", persisted.getName());
    }

    private User createUser() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String email = UUID.randomUUID() + "@homesync.test";

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                "test-password-hash",
                "Usuario de prueba",
                UserStatus.ACTIVE,
                now,
                now);

        return userRepository.save(user);
    }

    private void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of()));
    }

}
