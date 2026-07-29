package com.javatodev.finance.service;

import com.javatodev.finance.configuration.keycloak.KeycloakManager;
import com.javatodev.finance.exception.EntityNotFoundException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.UserRepresentation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KeycloakUserServiceTest {

    private static final String EMAIL = "test-user@example.invalid";
    private static final String AUTH_ID = "SYNTHETIC-AUTH-ID-001";

    private KeycloakManager keycloakManager;
    private RealmResource realmResource;
    private UsersResource usersResource;
    private KeycloakUserService keycloakUserService;

    @BeforeEach
    void setUp() {
        keycloakManager = mock(KeycloakManager.class);
        realmResource = mock(RealmResource.class);
        usersResource = mock(UsersResource.class);
        when(keycloakManager.getKeyCloakInstanceWithRealm()).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        keycloakUserService = new KeycloakUserService(keycloakManager);
    }

    private UserRepresentation representation() {
        UserRepresentation userRepresentation = new UserRepresentation();
        userRepresentation.setId(AUTH_ID);
        userRepresentation.setEmail(EMAIL);
        userRepresentation.setFirstName("TestFirst");
        userRepresentation.setLastName("TestLast");
        return userRepresentation;
    }

    @Test
    void createUserReturnsResponseStatusCode() {
        Response response = mock(Response.class);
        when(response.getStatus()).thenReturn(201);
        UserRepresentation userRepresentation = representation();
        when(usersResource.create(userRepresentation)).thenReturn(response);

        assertEquals(201, keycloakUserService.createUser(userRepresentation));
        verify(usersResource).create(userRepresentation);
    }

    @Test
    void updateUserDelegatesToUserResource() {
        UserResource userResource = mock(UserResource.class);
        when(usersResource.get(AUTH_ID)).thenReturn(userResource);
        UserRepresentation userRepresentation = representation();

        keycloakUserService.updateUser(userRepresentation);

        verify(usersResource).get(AUTH_ID);
        verify(userResource).update(userRepresentation);
    }

    @Test
    void readUserByEmailDelegatesToSearch() {
        List<UserRepresentation> expected = List.of(representation());
        when(usersResource.search(EMAIL)).thenReturn(expected);

        assertEquals(expected, keycloakUserService.readUserByEmail(EMAIL));
        verify(usersResource).search(EMAIL);
    }

    @Test
    void readUserReturnsRepresentation() {
        UserResource userResource = mock(UserResource.class);
        UserRepresentation expected = representation();
        when(usersResource.get(AUTH_ID)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(expected);

        assertSame(expected, keycloakUserService.readUser(AUTH_ID));
        verify(userResource).toRepresentation();
    }

    @Test
    void readUserThrowsEntityNotFoundWhenClientFails() {
        when(usersResource.get(AUTH_ID)).thenThrow(new IllegalStateException("keycloak unavailable"));

        assertThrows(EntityNotFoundException.class, () -> keycloakUserService.readUser(AUTH_ID));
        verify(usersResource).get(AUTH_ID);
    }
}
