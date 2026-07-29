package com.javatodev.finance.controller;

import com.javatodev.finance.model.dto.Status;
import com.javatodev.finance.model.dto.User;
import com.javatodev.finance.model.dto.UserUpdateRequest;
import com.javatodev.finance.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserControllerTest {

    private UserService userService;
    private UserController userController;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        userController = new UserController(userService);
    }

    private User syntheticUser() {
        User user = new User();
        user.setId(1L);
        user.setEmail("test-user@example.invalid");
        user.setIdentification("SYNTHETIC-ID-001");
        user.setAuthId("SYNTHETIC-AUTH-ID-001");
        user.setStatus(Status.PENDING);
        return user;
    }

    @Test
    void createUserDelegatesToService() {
        User request = syntheticUser();
        request.setPassword("dummy-password");
        User created = syntheticUser();
        when(userService.createUser(request)).thenReturn(created);

        ResponseEntity<User> response = userController.createUser(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(created, response.getBody());
        verify(userService).createUser(request);
    }

    @Test
    void updateUserDelegatesToService() {
        UserUpdateRequest updateRequest = new UserUpdateRequest();
        updateRequest.setStatus(Status.APPROVED);
        User updated = syntheticUser();
        updated.setStatus(Status.APPROVED);
        when(userService.updateUser(1L, updateRequest)).thenReturn(updated);

        ResponseEntity<User> response = userController.updateUser(1L, updateRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(updated, response.getBody());
        verify(userService).updateUser(1L, updateRequest);
    }

    @Test
    void readUsersDelegatesToService() {
        Pageable pageable = PageRequest.of(0, 10);
        List<User> users = List.of(syntheticUser());
        when(userService.readUsers(pageable)).thenReturn(users);

        ResponseEntity<List<User>> response = userController.readUsers(pageable);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(users, response.getBody());
        verify(userService).readUsers(pageable);
    }

    @Test
    void readUserDelegatesToService() {
        User user = syntheticUser();
        when(userService.readUser(1L)).thenReturn(user);

        ResponseEntity<User> response = userController.readUser(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(user, response.getBody());
        verify(userService).readUser(1L);
    }
}
