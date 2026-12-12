package tn.enicarthage.hopital.gateway.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class Jetons {
    private final SecretKey cle;
    private final Duration duree;

    public Jetons(@Value("${app.jwt.secret}") String secret,
                  @Value("${app.jwt.duree-minutes}") long minutes) {
        this.cle = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.duree = Duration.ofMinutes(minutes);
    }

    public String creer(String medecinId, String nom, String role) {
        Instant maintenant = Instant.now();
        return Jwts.builder()
                .subject(medecinId)
                .claim("nom", nom)
                .claim("role", role)
                .issuedAt(Date.from(maintenant))
                .expiration(Date.from(maintenant.plus(duree)))
                .signWith(cle, Jwts.SIG.HS256)
                .compact();
    }

    /** Lève une exception si la signature est fausse ou le jeton expiré. */
    public Claims lire(String jeton) {
        return Jwts.parser().verifyWith(cle).build().parseSignedClaims(jeton).getPayload();
    }
}
