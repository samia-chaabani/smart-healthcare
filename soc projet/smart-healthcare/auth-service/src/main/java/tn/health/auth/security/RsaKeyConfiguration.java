package tn.health.auth.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Configuration
public class RsaKeyConfiguration {

    private final RSAKey signingKey;

    public RsaKeyConfiguration(
            @Value("${jwt.private-key:}") String privateKey,
            @Value("${jwt.private-key-file:}") String privateKeyFile,
            @Value("${jwt.public-key:}") String publicKey,
            @Value("${jwt.public-key-file:}") String publicKeyFile,
            @Value("${jwt.key-id}") String keyId) {
        try {
            PrivateKey privatePart = readPrivateKey(resolve(privateKey, privateKeyFile));
            PublicKey publicPart = readPublicKey(resolve(publicKey, publicKeyFile));
            verifyPair(privatePart, publicPart);
            this.signingKey = new RSAKey.Builder((RSAPublicKey) publicPart)
                    .privateKey((RSAPrivateKey) privatePart)
                    .keyID(keyId)
                    .build();
        } catch (Exception e) {
            throw new IllegalStateException("JWT RSA keys are missing or invalid", e);
        }
    }

    @Bean
    JWKSource<SecurityContext> jwkSource() {
        JWKSet set = new JWKSet(signingKey);
        return (selector, context) -> selector.select(set);
    }

    @Bean
    JwtEncoder jwtEncoder(JWKSource<SecurityContext> jwkSource) {
        return new NimbusJwtEncoder(jwkSource);
    }

    public RSAKey publicJwk() {
        return signingKey.toPublicJWK();
    }

    private static String resolve(String value, String file) throws IOException {
        if (value != null && !value.isBlank()) return value;
        if (file != null && !file.isBlank()) return Files.readString(Path.of(file));
        throw new IllegalArgumentException("Set a key value or key file");
    }

    private static PrivateKey readPrivateKey(String pem) throws Exception {
        byte[] bytes = decodePem(pem, "PRIVATE KEY");
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(bytes));
    }

    private static PublicKey readPublicKey(String pem) throws Exception {
        byte[] bytes = decodePem(pem, "PUBLIC KEY");
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(bytes));
    }

    private static byte[] decodePem(String pem, String label) {
        String normalized = pem.replace("-----BEGIN " + label + "-----", "")
                .replace("-----END " + label + "-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(normalized);
    }

    private static void verifyPair(PrivateKey privateKey, PublicKey publicKey) throws Exception {
        byte[] challenge = "healthcare-jwt-key-check".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(challenge);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        if (!verifier.verify(signature)) throw new IllegalArgumentException("JWT public and private keys do not match");
    }
}
