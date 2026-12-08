package com.rubiocam.rate_fm.auth;

import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.rubiocam.rate_fm.user.User;
import com.rubiocam.rate_fm.user.UserIdentity;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 72) String password, // bcrypt ignores bytes past 72
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{3,30}$",
                    message = "must be 3-30 letters, numbers or underscores") String username,
            @Size(max = 100) String displayName) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record UserView(Long id, String username, String displayName, String email, List<String> providers) {
        public static UserView of(User user) {
            return new UserView(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(),
                    user.getIdentities().stream().map(UserIdentity::getProvider).map(Enum::name).sorted().toList());
        }
    }

    public record AuthResponse(String token, UserView user) {
    }
}
