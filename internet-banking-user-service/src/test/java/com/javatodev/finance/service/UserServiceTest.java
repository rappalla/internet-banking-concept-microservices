package com.javatodev.finance.service;

import com.javatodev.finance.exception.EntityNotFoundException;
import com.javatodev.finance.exception.InvalidBankingUserException;
import com.javatodev.finance.exception.InvalidEmailException;
import com.javatodev.finance.exception.UserAlreadyRegisteredException;
import com.javatodev.finance.model.dto.Status;
import com.javatodev.finance.model.dto.User;
import com.javatodev.finance.model.dto.UserUpdateRequest;
import com.javatodev.finance.model.entity.UserEntity;
import com.javatodev.finance.model.repository.UserRepository;
import com.javatodev.finance.model.rest.response.UserResponse;
import com.javatodev.finance.service.rest.BankingCoreRestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private static final String EMAIL = "test-user@example.invalid";
    private static final String IDENTIFICATION = "SYNTHETIC-ID-001";
    private static final String AUTH_ID = "SYNTHETIC-AUTH-ID-001";

    private KeycloakUserService keycloakUserService;
    private UserRepository userRepository;
    private BankingCoreRestClient bankingCoreRestClient;
    private UserService userService;

    @BeforeEach
    void setUp() {
        keycloakUserService = mock(KeycloakUserService.class);
        userRepository = mock(UserRepository.class);
        bankingCoreRestClient = mock(BankingCoreRestClient.class);
        userService = new UserService(keycloakUserService, userRepository, bankingCoreRestClient);
    }

    private User synteticUserRequest() {
        User user = new User();
        user.setEmail(EMAIL);
        user.setIdentification(IDENTIFICATION);
        user.setPassword("dummy-password");
        return user;
    }

    private UserResponse coreUserResponse(String email) {
        UserResponse userResponse = new UserResponse();
        userResponse.setId(1);
        userResponse.setEmail(email);
        userResponse.setFirstName("TestFirst");
        userResponse.setLastName("TestLast");
        userResponse.setIdentificationNumber(IDENTIFICATION);
        return userResponse;
    }

    private UserRepresentation keycloakUser(String id) {
        UserRepresentation userRepresentation = new UserRepresentation();
        userRepresentation.setId(id);
        userRepresentation.setEmail(EMAIL);
        return userRepresentation;
    }

    @Test
    void createUserThrowsWhenEmailAlreadyRegistered() {
        when(keycloakUserService.readUserByEmail(EMAIL)).thenReturn(List.of(keycloakUser(AUTH_ID)));

        assertThrows(UserAlreadyRegisteredException.class, () -> userService.createUser(synteticUserRequest()));

        verify(bankingCoreRestClient, never()).readUser(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserThrowsWhenCoreEmailDoesNotMatchRequestEmail() {
        when(keycloakUserService.readUserByEmail(EMAIL)).thenReturn(Collections.emptyList());
        when(bankingCoreRestClient.readUser(IDENTIFICATION)).thenReturn(coreUserResponse("other-user@example.invalid"));

        assertThrows(InvalidEmailException.class, () -> userService.createUser(synteticUserRequest()));

        verify(keycloakUserService, never()).createUser(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserPersistsPendingUserOnHappyPath() {
        when(keycloakUserService.readUserByEmail(EMAIL))
                .thenReturn(Collections.emptyList())
                .thenReturn(List.of(keycloakUser(AUTH_ID)));
        when(bankingCoreRestClient.readUser(IDENTIFICATION)).thenReturn(coreUserResponse(EMAIL));
        when(keycloakUserService.createUser(any(UserRepresentation.class))).thenReturn(201);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = userService.createUser(synteticUserRequest());

        assertEquals(Status.PENDING, created.getStatus());
        assertEquals(AUTH_ID, created.getAuthId());
        assertEquals(IDENTIFICATION, created.getIdentification());

        ArgumentCaptor<UserEntity> entityCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(entityCaptor.capture());
        assertEquals(AUTH_ID, entityCaptor.getValue().getAuthId());
        assertEquals(Status.PENDING, entityCaptor.getValue().getStatus());

        ArgumentCaptor<UserRepresentation> keycloakCaptor = ArgumentCaptor.forClass(UserRepresentation.class);
        verify(keycloakUserService).createUser(keycloakCaptor.capture());
        UserRepresentation sentToKeycloak = keycloakCaptor.getValue();
        assertEquals(EMAIL, sentToKeycloak.getUsername());
        assertEquals("TestFirst", sentToKeycloak.getFirstName());
        assertFalse(sentToKeycloak.isEnabled());
        assertEquals("dummy-password", sentToKeycloak.getCredentials().get(0).getValue());
    }

    @Test
    void createUserThrowsWhenCoreUserMissing() {
        when(keycloakUserService.readUserByEmail(EMAIL)).thenReturn(Collections.emptyList());
        when(bankingCoreRestClient.readUser(IDENTIFICATION)).thenReturn(new UserResponse());

        assertThrows(InvalidBankingUserException.class, () -> userService.createUser(synteticUserRequest()));

        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserThrowsWhenKeycloakCreationIsNotCreated() {
        when(keycloakUserService.readUserByEmail(EMAIL)).thenReturn(Collections.emptyList());
        when(bankingCoreRestClient.readUser(IDENTIFICATION)).thenReturn(coreUserResponse(EMAIL));
        when(keycloakUserService.createUser(any(UserRepresentation.class))).thenReturn(409);

        assertThrows(InvalidBankingUserException.class, () -> userService.createUser(synteticUserRequest()));

        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUserThrowsWhenUserAbsent() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        UserUpdateRequest request = new UserUpdateRequest();
        request.setStatus(Status.APPROVED);

        assertThrows(EntityNotFoundException.class, () -> userService.updateUser(99L, request));

        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUserEnablesKeycloakUserWhenApproved() {
        UserEntity entity = new UserEntity();
        entity.setId(1L);
        entity.setAuthId(AUTH_ID);
        entity.setStatus(Status.PENDING);
        when(userRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(keycloakUserService.readUser(AUTH_ID)).thenReturn(keycloakUser(AUTH_ID));
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserUpdateRequest request = new UserUpdateRequest();
        request.setStatus(Status.APPROVED);

        User updated = userService.updateUser(1L, request);

        assertEquals(Status.APPROVED, updated.getStatus());

        ArgumentCaptor<UserRepresentation> keycloakCaptor = ArgumentCaptor.forClass(UserRepresentation.class);
        verify(keycloakUserService).updateUser(keycloakCaptor.capture());
        assertEquals(Boolean.TRUE, keycloakCaptor.getValue().isEnabled());
        assertEquals(Boolean.TRUE, keycloakCaptor.getValue().isEmailVerified());

        ArgumentCaptor<UserEntity> entityCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(entityCaptor.capture());
        assertEquals(Status.APPROVED, entityCaptor.getValue().getStatus());
    }

    @Test
    void updateUserSkipsKeycloakWhenStatusIsNotApproved() {
        UserEntity entity = new UserEntity();
        entity.setId(2L);
        entity.setAuthId(AUTH_ID);
        entity.setStatus(Status.PENDING);
        when(userRepository.findById(2L)).thenReturn(Optional.of(entity));
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserUpdateRequest request = new UserUpdateRequest();
        request.setStatus(Status.DISABLED);

        User updated = userService.updateUser(2L, request);

        assertEquals(Status.DISABLED, updated.getStatus());
        verify(keycloakUserService, never()).readUser(any());
        verify(keycloakUserService, never()).updateUser(any());
        verify(userRepository).save(entity);
    }

    @Test
    void readUserReturnsMappedUser() {
        UserEntity entity = new UserEntity();
        entity.setId(3L);
        entity.setAuthId(AUTH_ID);
        entity.setIdentification(IDENTIFICATION);
        entity.setStatus(Status.APPROVED);
        when(userRepository.findById(3L)).thenReturn(Optional.of(entity));

        User user = userService.readUser(3L);

        assertEquals(3L, user.getId());
        assertEquals(AUTH_ID, user.getAuthId());
        assertEquals(IDENTIFICATION, user.getIdentification());
        assertEquals(Status.APPROVED, user.getStatus());
        verify(userRepository).findById(3L);
    }

    @Test
    void readUserThrowsWhenUserAbsent() {
        when(userRepository.findById(4L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> userService.readUser(4L));
    }

    @Test
    void readUsersMapsPagedEntitiesAndEnrichesFromKeycloak() {
        UserEntity entity = new UserEntity();
        entity.setId(5L);
        entity.setAuthId(AUTH_ID);
        entity.setIdentification(IDENTIFICATION);
        entity.setStatus(Status.PENDING);
        Pageable pageable = Pageable.unpaged();
        when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(entity)));
        when(keycloakUserService.readUser(AUTH_ID)).thenReturn(keycloakUser(AUTH_ID));

        List<User> users = userService.readUsers(pageable);

        assertEquals(1, users.size());
        assertEquals(EMAIL, users.get(0).getEmail());
        assertEquals(IDENTIFICATION, users.get(0).getIdentification());
        verify(userRepository).findAll(pageable);
        verify(keycloakUserService).readUser(AUTH_ID);
    }
}
