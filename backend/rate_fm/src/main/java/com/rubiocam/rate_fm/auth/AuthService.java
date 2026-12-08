package com.rubiocam.rate_fm.auth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.rubiocam.rate_fm.auth.AuthDtos.AuthResponse;
import com.rubiocam.rate_fm.auth.AuthDtos.LoginRequest;
import com.rubiocam.rate_fm.auth.AuthDtos.RegisterRequest;
import com.rubiocam.rate_fm.auth.AuthDtos.UserView;
import com.rubiocam.rate_fm.user.IdentityProvider;
import com.rubiocam.rate_fm.user.User;
import com.rubiocam.rate_fm.user.UserIdentityRepository;
import com.rubiocam.rate_fm.user.UserRepository;

@Service
public class AuthService {

    private final UserRepository users;
    private final UserIdentityRepository identities;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    public AuthService(UserRepository users, UserIdentityRepository identities,
                       PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.identities = identities;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with that email already exists");
        }
        if (users.existsByUsernameIgnoreCase(req.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is taken");
        }
        String displayName = req.displayName() == null || req.displayName().isBlank()
                ? req.username() : req.displayName().trim();
        User user = new User(req.username(), displayName, email);
        user.addIdentity(IdentityProvider.EMAIL, email, passwordEncoder.encode(req.password()));
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email or username already in use");
        }
        return new AuthResponse(tokens.issue(user), UserView.of(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        var identity = identities.findWithUser(IdentityProvider.EMAIL, email)
                .filter(i -> passwordEncoder.matches(req.password(), i.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        User user = identity.getUser();
        return new AuthResponse(tokens.issue(user), UserView.of(user));
    }

    @Transactional(readOnly = true)
    public UserView me(long userId) {
        return users.findById(userId).map(UserView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
    }
}
