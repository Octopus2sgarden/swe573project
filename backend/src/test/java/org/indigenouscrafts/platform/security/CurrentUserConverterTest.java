package org.indigenouscrafts.platform.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.Role;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class CurrentUserConverterTest {

    @Mock private UserRepository userRepository;
    @InjectMocks private CurrentUserConverter converter;

    // An old token that still says USER: the database decides.
    private final Jwt token = Jwt.withTokenValue("t").header("alg", "HS256").subject("5").claim("role", "USER")
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600)).build();

    @Test
    void roleComesFromTheDatabase_notFromTheToken() {
        AppUser ayse = AppUser.local("ayse", "ayse@example.com", "hash");
        ayse.setRole(Role.ADMIN);
        when(userRepository.findById(5L)).thenReturn(Optional.of(ayse));

        AbstractAuthenticationToken auth = converter.convert(token);

        assertEquals("ROLE_ADMIN", auth.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void suspendedUser_isRejectedEvenWithAValidToken() {
        AppUser ayse = AppUser.local("ayse", "ayse@example.com", "hash");
        ayse.setStatus(UserStatus.SUSPENDED);
        when(userRepository.findById(5L)).thenReturn(Optional.of(ayse));

        assertThrows(DisabledException.class, () -> converter.convert(token));
    }
}
