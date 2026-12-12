package tn.enicarthage.hopital.constantes.domaine;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Accès aux tables {@code mesure} et {@code capteur_statut} de constantes_db. */
@Repository
public class MesureRepository {

    private static final String COLONNES = "id, capteur_id, horodatage_emission, horodatage_reception, "
            + "frequence_cardiaque, saturation, temperature, tension_systolique, frequence_respiratoire";

    private final JdbcTemplate jdbc;

    public MesureRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Enregistre la mesure et met à jour la date de dernière mesure du capteur, dans une même transaction. */
    @Transactional
    public void enregistrer(MesureVitale m) {
        jdbc.update("INSERT INTO mesure (" + COLONNES + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                m.id(), m.capteurId(), utc(m.horodatageEmission()), utc(m.horodatageReception()),
                m.frequenceCardiaque(), m.saturation(), m.temperature(), m.tensionSystolique(),
                m.frequenceRespiratoire());
        jdbc.update("""
                MERGE INTO capteur_statut AS c
                USING (VALUES (CAST(? AS VARCHAR(64)), CAST(? AS TIMESTAMP WITH TIME ZONE))) AS v (capteur_id, derniere)
                ON c.capteur_id = v.capteur_id
                WHEN MATCHED THEN UPDATE SET derniere_mesure_le = v.derniere
                WHEN NOT MATCHED THEN INSERT (capteur_id, derniere_mesure_le) VALUES (v.capteur_id, v.derniere)
                """, m.capteurId(), utc(m.horodatageReception()));
    }

    public Optional<MesureVitale> derniere(String capteurId) {
        List<MesureVitale> resultat = jdbc.query("SELECT " + COLONNES + " FROM mesure WHERE capteur_id = ? "
                + "ORDER BY horodatage_emission DESC LIMIT 1", MesureRepository::lire, capteurId);
        return resultat.stream().findFirst();
    }

    /** Parcourt les mesures d'un capteur entre deux dates incluses, de la plus ancienne à la plus récente. */
    public void parcourirHistorique(String capteurId, Instant debut, Instant fin, Consumer<MesureVitale> action) {
        jdbc.query("SELECT " + COLONNES + " FROM mesure WHERE capteur_id = ? "
                        + "AND horodatage_emission >= ? AND horodatage_emission <= ? ORDER BY horodatage_emission",
                rs -> {
                    action.accept(lire(rs, 0));
                },
                capteurId, utc(debut), utc(fin));
    }

    public Optional<Instant> derniereMesureLe(String capteurId) {
        List<Instant> resultat = jdbc.query("SELECT derniere_mesure_le FROM capteur_statut WHERE capteur_id = ?",
                (rs, i) -> rs.getObject(1, OffsetDateTime.class).toInstant(), capteurId);
        return resultat.stream().findFirst();
    }

    private static MesureVitale lire(ResultSet rs, int ligne) throws SQLException {
        return new MesureVitale(
                rs.getObject("id", UUID.class),
                rs.getString("capteur_id"),
                rs.getObject("horodatage_emission", OffsetDateTime.class).toInstant(),
                rs.getObject("horodatage_reception", OffsetDateTime.class).toInstant(),
                rs.getInt("frequence_cardiaque"),
                rs.getInt("saturation"),
                rs.getDouble("temperature"),
                rs.getInt("tension_systolique"),
                rs.getInt("frequence_respiratoire"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
