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
import org.springframework.web.server.ResponseStatusException;

import com.homesync.household.dto.CreateInvitationResponse;
import com.homesync.household.entity.Household;
import com.homesync.household.entity.HouseholdInvitation;
import com.homesync.household.entity.HouseholdMembership;
import com.homesync.household.entity.HouseholdRole;
import com.homesync.household.exception.HouseholdAlreadyMemberException;
import com.homesync.household.exception.InvalidInvitationException;
import com.homesync.household.repository.HouseholdInvitationRepository;
import com.homesync.household.repository.HouseholdMembershipRepository;
import com.homesync.household.repository.HouseholdRepository;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class HouseholdInvitationServiceIntegrationTest {

    private final HouseholdInvitationService invitationService;
    private final HouseholdInvitationRepository invitationRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final HouseholdRepository householdRepository;
    private final UserRepository userRepository;
    private final InvitationTokenService invitationTokenService;

    private User currentUser;

    private final List<UUID> createdHouseholdIds = new java.util.ArrayList<>();
    private final List<UUID> createdUserIds = new java.util.ArrayList<>();

    @BeforeEach
    void setUp() {
        currentUser = createUser("Administrador");
        authenticateAs(currentUser);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();

        // Eliminamos primero las entidades dependientes.
        invitationRepository.findAll().stream()
                .filter(i -> createdHouseholdIds.contains(i.getHouseholdId()))
                .forEach(invitationRepository::delete);

        membershipRepository.findAll().stream()
                .filter(m -> createdHouseholdIds.contains(m.getHouseholdId()))
                .forEach(membershipRepository::delete);

        createdHouseholdIds.forEach(householdRepository::deleteById);
        createdUserIds.forEach(userRepository::deleteById);
    }

    @Test
    void createInvitation_shouldGenerateTokenAndExpireAfterSevenDays() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        OffsetDateTime beforeCreation = OffsetDateTime.now(ZoneOffset.UTC);

        // Act
        CreateInvitationResponse response = invitationService.createInvitation(household.getId());

        // Assert
        assertNotNull(response.invitationId());
        assertEquals(household.getId(), response.householdId());
        assertNotNull(response.token());
        assertFalse(response.token().isBlank());

        assertTrue(response.expiresAt().isAfter(beforeCreation.plusDays(6)));
        assertTrue(response.expiresAt().isBefore(beforeCreation.plusDays(8)));

        HouseholdInvitation persisted = invitationRepository
                .findByTokenHash(invitationTokenService.hashToken(response.token()))
                .orElseThrow();

        assertEquals(response.invitationId(), persisted.getId());
        assertNotEquals(response.token(), persisted.getTokenHash());
        assertNull(persisted.getConsumedAt());
        assertNull(persisted.getRevokedAt());
    }

    @Test
    void createInvitation_shouldFailWhenCurrentUserIsNotAdmin() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        User member = createUser("Miembro");
        createMembership(household.getId(), member.getId(), HouseholdRole.MEMBER);

        authenticateAs(member);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.createInvitation(household.getId()));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void acceptInvitation_shouldCreateMembershipAndConsumeInvitation() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        CreateInvitationResponse invitation = invitationService.createInvitation(household.getId());

        User invitedUser = createUser("Invitado");
        authenticateAs(invitedUser);

        // Act
        Household acceptedHousehold = invitationService.acceptInvitation(invitation.token());

        // Assert: household
        assertEquals(household.getId(), acceptedHousehold.getId());

        // Assert: membership
        HouseholdMembership membership = membershipRepository
                .findByHouseholdIdAndUserIdAndStatus(
                        household.getId(),
                        invitedUser.getId(),
                        "ACTIVE")
                .orElseThrow();

        assertEquals(HouseholdRole.MEMBER, membership.getRole());

        // Assert: invitation consumption
        HouseholdInvitation persisted = invitationRepository
                .findById(invitation.invitationId())
                .orElseThrow();

        assertNotNull(persisted.getConsumedAt());
    }

    @Test
    void acceptInvitation_shouldRejectInvalidToken() {
        // Arrange
        User invitedUser = createUser("Invitado");
        authenticateAs(invitedUser);

        // Act & Assert
        assertThrows(
                InvalidInvitationException.class,
                () -> invitationService.acceptInvitation("invalid-token"));
    }

    @Test
    void acceptInvitation_shouldRejectExpiredInvitation() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1);

        HouseholdInvitation invitation = createInvitation(
                household.getId(),
                currentUser.getId(),
                expiresAt);

        User invitedUser = createUser("Invitado");
        authenticateAs(invitedUser);

        String token = getRawToken(invitation);

        // Act & Assert
        assertThrows(
                InvalidInvitationException.class,
                () -> invitationService.acceptInvitation(token));

        HouseholdInvitation persisted = invitationRepository
                .findById(invitation.getId())
                .orElseThrow();

        assertNull(persisted.getConsumedAt());
    }

    @Test
    void acceptInvitation_shouldRejectRevokedInvitation() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        CreateInvitationResponse invitation = invitationService.createInvitation(household.getId());

        invitationService.revokeInvitation(
                household.getId(),
                invitation.invitationId());

        User invitedUser = createUser("Invitado");
        authenticateAs(invitedUser);

        // Act & Assert
        assertThrows(
                InvalidInvitationException.class,
                () -> invitationService.acceptInvitation(invitation.token()));
    }

    @Test
    void acceptInvitation_shouldRejectAlreadyConsumedInvitation() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        CreateInvitationResponse invitation = invitationService.createInvitation(household.getId());

        User firstUser = createUser("Primer invitado");
        authenticateAs(firstUser);

        invitationService.acceptInvitation(invitation.token());

        User secondUser = createUser("Segundo invitado");
        authenticateAs(secondUser);

        // Act & Assert
        assertThrows(
                InvalidInvitationException.class,
                () -> invitationService.acceptInvitation(invitation.token()));
    }

    @Test
    void acceptInvitation_shouldFailWhenUserAlreadyBelongsToHousehold() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        CreateInvitationResponse invitation = invitationService.createInvitation(household.getId());

        // Act
        HouseholdAlreadyMemberException exception = assertThrows(
                HouseholdAlreadyMemberException.class,
                () -> invitationService.acceptInvitation(invitation.token()));

        // Assert
        assertEquals("Ya perteneces a este hogar.", exception.getMessage());

        HouseholdInvitation persisted = invitationRepository
                .findById(invitation.invitationId())
                .orElseThrow();

        // La invitación no debe consumirse si el usuario ya es miembro.
        assertNull(persisted.getConsumedAt());
    }

    @Test
    void revokeInvitation_shouldSetRevokedAt() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        CreateInvitationResponse invitation = invitationService.createInvitation(household.getId());

        // Act
        invitationService.revokeInvitation(
                household.getId(),
                invitation.invitationId());

        // Assert
        HouseholdInvitation persisted = invitationRepository
                .findById(invitation.invitationId())
                .orElseThrow();

        assertNotNull(persisted.getRevokedAt());
        assertNull(persisted.getConsumedAt());
    }

    @Test
    void revokeInvitation_shouldFailWhenCurrentUserIsNotAdmin() {
        // Arrange
        Household household = createHouseholdWithAdmin(currentUser);

        CreateInvitationResponse invitation = invitationService.createInvitation(household.getId());

        User member = createUser("Miembro");
        createMembership(household.getId(), member.getId(), HouseholdRole.MEMBER);

        authenticateAs(member);

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.revokeInvitation(
                        household.getId(),
                        invitation.invitationId()));

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void revokeInvitation_shouldFailWhenInvitationDoesNotBelongToHousehold() {
        // Arrange
        Household firstHousehold = createHouseholdWithAdmin(currentUser);
        CreateInvitationResponse invitation = invitationService.createInvitation(firstHousehold.getId());

        Household secondHousehold = createHouseholdWithAdmin(currentUser);

        // Act & Assert
        assertThrows(
                InvalidInvitationException.class,
                () -> invitationService.revokeInvitation(
                        secondHousehold.getId(),
                        invitation.invitationId()));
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

        return membershipRepository.save(new HouseholdMembership(
                UUID.randomUUID(),
                householdId,
                userId,
                role,
                now,
                now,
                now));
    }

    private HouseholdInvitation createInvitation(
            UUID householdId,
            UUID createdBy,
            OffsetDateTime expiresAt) {

        // Simulamos que la invitación se creó siete días antes de expirar.
        OffsetDateTime createdAt = expiresAt.minusDays(7);

        String rawToken = invitationTokenService.generateToken();

        HouseholdInvitation invitation = invitationRepository.save(
                new HouseholdInvitation(
                        UUID.randomUUID(),
                        householdId,
                        createdBy,
                        invitationTokenService.hashToken(rawToken),
                        createdAt,
                        expiresAt));

        // Guardamos el token temporalmente para recuperarlo en el test.
        rawTokens.put(invitation.getId(), rawToken);

        return invitation;
    }

    private final java.util.Map<UUID, String> rawTokens = new java.util.HashMap<>();

    private String getRawToken(HouseholdInvitation invitation) {
        return rawTokens.get(invitation.getId());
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

    private void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of()));
    }

}
