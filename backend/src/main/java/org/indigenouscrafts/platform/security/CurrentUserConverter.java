package org.indigenouscrafts.platform.security;

import java.util.List;

import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Turns a valid login token into "who is this and what may they do" (admin page).
 *
 * <p>The token says who the user is, but role and status are read from the database on every
 * request. Otherwise a blocked user, or an admin whose role was taken away, could go on for up to
 * one hour with the old token. One small query by primary key per request is cheap at our size.
 */
@Component
public class CurrentUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    public CurrentUserConverter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        AppUser user = userRepository.findById(Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new DisabledException("This account no longer exists."));
        if (user.getStatus() == UserStatus.SUSPENDED) {
            // An AuthenticationException here becomes 401: the browser treats the user as logged out.
            throw new DisabledException("This account is suspended.");
        }
        return new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())), jwt.getSubject());
    }

    /** True when the user of the current request is an admin (role from the database, see above). */
    public static boolean isAdmin() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
