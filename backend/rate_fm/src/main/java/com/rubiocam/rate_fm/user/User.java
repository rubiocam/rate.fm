package com.rubiocam.rate_fm.user;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;

    @Setter
    private String displayName;

    /** Nullable so other sign-in methods can be added later without requiring an email. */
    private String email;

    private Instant createdAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<UserIdentity> identities = new ArrayList<>();

    public User(String username, String displayName, String email) {
        this.username = username;
        this.displayName = displayName;
        this.email = email == null ? null : email.toLowerCase();
        this.createdAt = Instant.now();
    }

    public void addIdentity(IdentityProvider provider, String subject, String passwordHash) {
        identities.add(new UserIdentity(this, provider, subject, passwordHash));
    }
}
