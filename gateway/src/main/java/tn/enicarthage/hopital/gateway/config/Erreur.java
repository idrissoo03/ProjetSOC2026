package tn.enicarthage.hopital.gateway.config;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Format d'erreur commun (phase 2, section 11). */
public record Erreur(String code, String message, List<String> details, String correlationId, String horodatage) {
    public static Erreur de(String code, String message, String correlationId) {
        return de(code, message, List.of(), correlationId);
    }

    public static Erreur de(String code, String message, List<String> details, String correlationId) {
        return new Erreur(code, message, details == null ? List.of() : details,
                correlationId == null ? UUID.randomUUID().toString() : correlationId,
                Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
    }
}
