package org.indigenouscrafts.platform.auth;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import org.indigenouscrafts.platform.auth.dto.LoginRequest;
import org.indigenouscrafts.platform.auth.dto.TokenResponse;
import org.indigenouscrafts.platform.security.TokenService;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final ActivityLogService activityLog;   // #64

    public LoginService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                        TokenService tokenService, ActivityLogService activityLog) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.activityLog = activityLog;
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        AppUser user = userRepository.findByEmailIgnoreCase(request.email()).orElse(null);
        // #64: failed logins are logged too (user null = unknown e-mail). Many failures for one
        // account in a short time would show someone guessing its password.
        if (user == null) {
            activityLog.log(null, ActivityLog.Action.LOGIN_FAILED, null, null);
            throw new InvalidCredentialsException();
        }

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            activityLog.log(user.getId(), ActivityLog.Action.LOGIN_FAILED, "USER", user.getId());
            throw new InvalidCredentialsException();
        }

        // A suspended user (admin page) gets a clear message instead of "wrong password".
        // Checked after the password, so nobody learns that an e-mail exists without knowing its password.
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is suspended.");
        }

        activityLog.log(user.getId(), ActivityLog.Action.LOGIN, "USER", user.getId());
        String token = tokenService.createToken(user);
        return TokenResponse.bearer(token, tokenService.ttlSeconds());
    }
}