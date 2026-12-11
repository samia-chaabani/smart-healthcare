package tn.health.gateway;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtValidationTest {

    private KeyPair trusted;
    private KeyPair other;

    @BeforeEach
    void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        trusted = generator.generateKeyPair();
        other = generator.generateKeyPair();
    }

    @Test
    void rejectsExpiredAccessTokens() {
        JwtDecoder decoder = NimbusJwtDecoder.withPublicKey((java.security.interfaces.RSAPublicKey) trusted.getPublic()).build();
        JwtEncoder encoder = encoder(trusted);
        Instant now = Instant.now();
        String expired = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                JwtClaimsSet.builder().subject("p001").issuedAt(now.minusSeconds(120))
                        .expiresAt(now.minusSeconds(60)).build())).getTokenValue();

        assertThrows(JwtException.class, () -> decoder.decode(expired));
    }

    @Test
    void rejectsTokensSignedByAnUntrustedKey() {
        JwtDecoder decoder = NimbusJwtDecoder.withPublicKey((java.security.interfaces.RSAPublicKey) trusted.getPublic()).build();
        Instant now = Instant.now();
        String forged = encoder(other).encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                JwtClaimsSet.builder().subject("admin").issuedAt(now)
                        .expiresAt(now.plusSeconds(900)).claim("roles", java.util.List.of("ADMIN")).build())).getTokenValue();

        assertThrows(JwtException.class, () -> decoder.decode(forged));
    }

    private static JwtEncoder encoder(KeyPair pair) {
        RSAKey jwk = new RSAKey.Builder((java.security.interfaces.RSAPublicKey) pair.getPublic())
                .privateKey((java.security.interfaces.RSAPrivateKey) pair.getPrivate()).build();
        ImmutableJWKSet<SecurityContext> source = new ImmutableJWKSet<>(new JWKSet(jwk));
        return new NimbusJwtEncoder(source);
    }
}
