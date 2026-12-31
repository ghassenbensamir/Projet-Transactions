package tn.markethub.identity.internal.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.identity.UserInfo;
import tn.markethub.identity.UserRole;
import tn.markethub.identity.UserStatus;
import tn.markethub.identity.internal.domain.AppUserEntity;
import tn.markethub.identity.internal.domain.AppUserRepository;
import tn.markethub.identity.internal.domain.RefreshTokenEntity;
import tn.markethub.identity.internal.domain.RefreshTokenRepository;
import tn.markethub.shared.ApiException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    public static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<UserRole> SELF_ASSIGNABLE = Set.of(UserRole.BUYER, UserRole.SELLER, UserRole.LENDER);

    private final AppUserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(AppUserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public UserInfo register(String fullName, String email, String rawPassword, Set<UserRole> requestedRoles) {
        String normalizedEmail = normalizeEmail(email);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ApiException.conflict("An account already exists for this email");
        }
        if (requestedRoles == null || requestedRoles.isEmpty()) {
            throw ApiException.badRequest("At least one role is required");
        }
        if (!SELF_ASSIGNABLE.containsAll(requestedRoles)) {
            throw ApiException.badRequest("Only BUYER, SELLER and LENDER roles can be self-assigned");
        }
        if (rawPassword == null || rawPassword.length() < 8) {
            throw ApiException.badRequest("Password must contain at least 8 characters");
        }
        Set<UserRole> roles = new HashSet<>(requestedRoles);
        boolean requiresValidation = roles.contains(UserRole.SELLER) || roles.contains(UserRole.LENDER);
        UserStatus status = requiresValidation ? UserStatus.PENDING : UserStatus.ACTIVE;
        AppUserEntity user = new AppUserEntity(
                UUID.randomUUID(),
                normalizedEmail,
                passwordEncoder.encode(rawPassword),
                fullName == null ? "" : fullName.trim(),
                status,
                roles
        );
        userRepository.save(user);
        return toInfo(user);
    }

    @Transactional
    public AuthResult login(String email, String rawPassword) {
        AppUserEntity user = userRepository.findByEmailIgnoreCase(normalizeEmail(email))
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        if (!passwordEncoder.matches(rawPassword == null ? "" : rawPassword, user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("This account is suspended");
        }
        String accessToken = jwtService.issueAccessToken(user);
        String refreshToken = createRefreshToken(user);
        return new AuthResult(accessToken, refreshToken, toInfo(user));
    }

    @Transactional
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiException.unauthorized("Missing refresh token");
        }
        RefreshTokenEntity current = refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
        Instant now = Instant.now(clock);
        if (current.getRevokedAt() != null || current.getExpiresAt().isBefore(now)) {
            throw ApiException.unauthorized("Refresh token expired or revoked");
        }
        AppUserEntity user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> ApiException.unauthorized("Unknown account"));
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("This account is suspended");
        }
        String newRawToken = generateToken();
        RefreshTokenEntity replacement = new RefreshTokenEntity(
                UUID.randomUUID(), user.getId(), hash(newRawToken), now.plus(REFRESH_TOKEN_TTL));
        current.revoke(replacement.getId(), now);
        refreshTokenRepository.save(current);
        refreshTokenRepository.save(replacement);
        String accessToken = jwtService.issueAccessToken(user);
        return new AuthResult(accessToken, newRawToken, toInfo(user));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(hash(rawRefreshToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.revoke(null, Instant.now(clock));
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional(readOnly = true)
    public UserInfo currentUser(UUID userId) {
        AppUserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Unknown account"));
        return toInfo(user);
    }

    private String createRefreshToken(AppUserEntity user) {
        String raw = generateToken();
        RefreshTokenEntity entity = new RefreshTokenEntity(
                UUID.randomUUID(), user.getId(), hash(raw), Instant.now(clock).plus(REFRESH_TOKEN_TTL));
        refreshTokenRepository.save(entity);
        return raw;
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw ApiException.badRequest("Email is required");
        }
        return email.trim().toLowerCase();
    }

    private UserInfo toInfo(AppUserEntity user) {
        return new UserInfo(user.getId(), user.getEmail(), user.getFullName(), user.getStatus(), user.getRoles());
    }

    public record AuthResult(String accessToken, String refreshToken, UserInfo user) {
    }
}
