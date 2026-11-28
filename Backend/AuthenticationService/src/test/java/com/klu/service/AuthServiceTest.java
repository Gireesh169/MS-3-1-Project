package com.klu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.klu.dto.SignUpRequest;
import com.klu.entity.User;
import com.klu.enums.Role;
import com.klu.repository.AuthRepository;
import com.klu.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private SignUpRequest signUpRequest;
    private User testUser;

    @BeforeEach
    void setUp() {
        signUpRequest = new SignUpRequest();
        signUpRequest.setUsername("testuser");
        signUpRequest.setEmail("test@example.com");
        signUpRequest.setPassword("plainPassword");
        signUpRequest.setRole(Role.USER);

        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setEmail("test@example.com");
        testUser.setPassword("encodedPassword");
        testUser.setRole(Role.USER);
        testUser.setEnabled(true);
    }

    @Test
    void register_ShouldSaveUserWithEncodedPassword() {
        when(passwordEncoder.encode("plainPassword")).thenReturn("encodedPassword");

        authService.register(signUpRequest);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(repository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();
        assertEquals("testuser", savedUser.getUsername());
        assertEquals("test@example.com", savedUser.getEmail());
        assertEquals("encodedPassword", savedUser.getPassword());
        assertEquals(Role.USER, savedUser.getRole());
        assertTrue(savedUser.isEnabled());
        assertNotNull(savedUser.getCreatedAt());
    }

    @Test
    void login_WithValidCredentials_ShouldReturnJwtToken() {
        when(repository.findByUsername("testuser")).thenReturn(testUser);
        when(passwordEncoder.matches("plainPassword", "encodedPassword")).thenReturn(true);
        when(jwtService.generateToken("testuser", "USER")).thenReturn("mock-jwt-token");

        String token = authService.login("testuser", "plainPassword");

        assertNotNull(token);
        assertEquals("mock-jwt-token", token);
        verify(jwtService).generateToken("testuser", "USER");
    }

    @Test
    void login_WithNonExistentUser_ShouldReturnNull() {
        when(repository.findByUsername("unknownUser")).thenReturn(null);

        String token = authService.login("unknownUser", "plainPassword");

        assertNull(token);
        verify(jwtService, never()).generateToken(anyString(), anyString());
    }

    @Test
    void login_WithInvalidPassword_ShouldReturnNull() {
        when(repository.findByUsername("testuser")).thenReturn(testUser);
        when(passwordEncoder.matches("wrongPassword", "encodedPassword")).thenReturn(false);

        String token = authService.login("testuser", "wrongPassword");

        assertNull(token);
        verify(jwtService, never()).generateToken(anyString(), anyString());
    }
}
