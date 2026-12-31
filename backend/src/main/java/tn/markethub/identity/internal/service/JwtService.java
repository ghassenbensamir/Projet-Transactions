package tn.markethub.identity.internal.service;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import tn.markethub.identity.UserRole;
import tn.markethub.identity.UserStatus;
import tn.markethub.identity.internal.domain.AppUserEntity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class JwtService {

    public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);

    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    public JwtService(JwtEncoder jwtEncoder, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
    }

    public String issueAccessToken(AppUserEntity user) {
        Instant now = Instant.now(clock);
        Set<String> roles = effectiveRoles(user);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("markethub")
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(ACCESS_TOKEN_TTL))
                .claim("email", user.getEmail())
                .claim("roles", roles.stream().sorted().toList())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /**
     * A PENDING account keeps only the buyer role until an administrator validates it.
     * A SUSPENDED account has no authority at all.
     */
    public Set<String> effectiveRoles(AppUserEntity user) {
        if (user.getStatus() == UserStatus.SUSPENDED) {
            return Set.of();
        }
        if (user.getStatus() == UserStatus.PENDING) {
            return user.getRoles().stream()
                    .filter(r -> r == UserRole.BUYER)
                    .map(Enum::name)
                    .collect(Collectors.toSet());
        }
        return user.getRoles().stream().map(Enum::name).collect(Collectors.toSet());
    }
}

