package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.auth.AuthDtos.AuthenticatedUser;
import cn.edu.qhucraft.auth.AuthDtos.LoginRequest;
import cn.edu.qhucraft.auth.AuthDtos.RegisterRequest;
import cn.edu.qhucraft.auth.AuthDtos.UserView;
import cn.edu.qhucraft.auth.persistence.UserMapper;
import cn.edu.qhucraft.auth.persistence.UserRow;
import cn.edu.qhucraft.common.DomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatabaseAuthServiceTest {

    private UserMapper mapper;
    private PasswordEncoder encoder;
    private DatabaseAuthService service;

    @BeforeEach
    void setUp() {
        mapper = mock(UserMapper.class);
        encoder = new BCryptPasswordEncoder();
        service = new DatabaseAuthService(mapper, encoder);
    }

    @Test
    void registerCreatesMemberWithHashedPassword() {
        doAnswer(inv -> {
            UserRow r = inv.getArgument(0);
            r.setId(42L);
            return 1;
        }).when(mapper).insert(any(UserRow.class));

        UserView view = service.register(new RegisterRequest("Alice_01", "password123", "  Alice  "));
        assertEquals(42L, view.id());
        assertEquals("MEMBER", view.role());
        assertEquals("Alice", view.displayName());
    }

    @Test
    void registerDuplicateMapsToConflict() {
        when(mapper.insert(any(UserRow.class))).thenThrow(new DuplicateKeyException("dup"));
        DomainException ex = assertThrows(DomainException.class,
                () -> service.register(new RegisterRequest("bob", "password123", "Bob")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("USERNAME_TAKEN", ex.getCode());
    }

    @Test
    void registerRejectsLongUtf8Password() {
        String pw = "密".repeat(30);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.register(new RegisterRequest("carol", pw, "Carol")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void authenticateCorrect() {
        UserRow row = activeRow("MEMBER", null);
        row.setUsername("dave");
        row.setPasswordHash(encoder.encode("password123"));
        when(mapper.findByUsername("dave")).thenReturn(row);
        AuthenticatedUser result = service.authenticate(new LoginRequest("Dave", "password123"));
        assertEquals("dave", result.principal().username());
        assertEquals("MEMBER", result.view().role());
    }

    @Test
    void authenticateUnknown() {
        when(mapper.findByUsername(anyString())).thenReturn(null);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.authenticate(new LoginRequest("ghost", "password123")));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("BAD_CREDENTIALS", ex.getCode());
    }

    @Test
    void authenticateDisabled() {
        UserRow row = activeRow("MEMBER", null);
        row.setStatus("DISABLED");
        row.setPasswordHash(encoder.encode("password123"));
        when(mapper.findByUsername("eve")).thenReturn(row);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.authenticate(new LoginRequest("eve", "password123")));
        assertEquals("BAD_CREDENTIALS", ex.getCode());
    }

    @Test
    void authenticateWrongPassword() {
        UserRow row = activeRow("MEMBER", null);
        row.setPasswordHash(encoder.encode("password123"));
        when(mapper.findByUsername("frank")).thenReturn(row);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.authenticate(new LoginRequest("frank", "wrongpass")));
        assertEquals("BAD_CREDENTIALS", ex.getCode());
    }

    @Test
    void authenticateCorruptHashFailsGenerically() {
        UserRow row = activeRow("MEMBER", null);
        row.setPasswordHash("not-a-bcrypt-hash");
        when(mapper.findByUsername("gina")).thenReturn(row);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.authenticate(new LoginRequest("gina", "password123")));
        assertEquals("BAD_CREDENTIALS", ex.getCode());
    }

    @Test
    void staffRequiresPoint() {
        UserRow row = activeRow("STAFF", null);
        row.setPasswordHash(encoder.encode("password123"));
        when(mapper.findByUsername("hank")).thenReturn(row);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.authenticate(new LoginRequest("hank", "password123")));
        assertEquals("BAD_CREDENTIALS", ex.getCode());
    }

    @Test
    void memberWithPointRejected() {
        UserRow row = activeRow("MEMBER", 5L);
        row.setPasswordHash(encoder.encode("password123"));
        when(mapper.findByUsername("ivy")).thenReturn(row);
        DomainException ex = assertThrows(DomainException.class,
                () -> service.authenticate(new LoginRequest("ivy", "password123")));
        assertEquals("BAD_CREDENTIALS", ex.getCode());
    }

    @Test
    void requireActiveReturnsPrincipal() {
        UserRow row = activeRow("STAFF", 7L);
        when(mapper.findById(9L)).thenReturn(row);
        assertEquals(7L, service.requireActive(9L).assignedPickupPointId());
    }

    @Test
    void requireActiveMissing() {
        when(mapper.findById(99L)).thenReturn(null);
        DomainException ex = assertThrows(DomainException.class, () -> service.requireActive(99L));
        assertEquals("UNAUTHENTICATED", ex.getCode());
    }

    @Test
    void passwordHashNotReturnedInView() {
        UserRow row = activeRow("MEMBER", null);
        row.setPasswordHash(encoder.encode("password123"));
        when(mapper.findByUsername("joe")).thenReturn(row);
        AuthenticatedUser result = service.authenticate(new LoginRequest("joe", "password123"));
        assertNotEquals(row.getPasswordHash(), result.view().displayName());
        assertTrue(result.view().displayName() != null);
    }

    private static UserRow activeRow(String role, Long point) {
        UserRow row = new UserRow();
        row.setId(1L);
        row.setUsername("user");
        row.setDisplayName("User");
        row.setRole(role);
        row.setAssignedPickupPointId(point);
        row.setStatus("ACTIVE");
        return row;
    }
}
