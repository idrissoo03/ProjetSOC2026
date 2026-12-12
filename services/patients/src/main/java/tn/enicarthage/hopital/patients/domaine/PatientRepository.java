package tn.enicarthage.hopital.patients.domaine;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Accès aux tables {@code patient}, {@code traitement} et {@code informations_medicales}. */
@Repository
public class PatientRepository {

    private static final String COLONNES =
            "id, nom, prenom, date_naissance, telephone, adresse, capteur_id, medecin_id, actif, cree_le";
    private static final String FILTRE_LISTE = " FROM patient WHERE medecin_id = :medecin AND actif = TRUE"
            + " AND (CAST(:motif AS VARCHAR) IS NULL OR LOWER(nom) LIKE CAST(:motif AS VARCHAR) ESCAPE '\\' OR LOWER(prenom) LIKE CAST(:motif AS VARCHAR) ESCAPE '\\')";

    private final JdbcClient jdbc;

    public PatientRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Patient> parId(UUID id) {
        return jdbc.sql("SELECT " + COLONNES + " FROM patient WHERE id = ?")
                .param(id).query(PatientRepository::lire).optional();
    }

    public boolean capteurUtilise(String capteurId) {
        return jdbc.sql("SELECT COUNT(*) FROM patient WHERE capteur_id = ?")
                .param(capteurId).query(Long.class).single() > 0;
    }

    public void inserer(Patient p) {
        jdbc.sql("INSERT INTO patient (" + COLONNES + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(p.id(), p.nom(), p.prenom(), p.dateNaissance(), p.telephone(), p.adresse(),
                        p.capteurId(), p.medecinId(), p.actif(), utc(p.creeLe()))
                .update();
    }

    /** PAT-04 : informations d'identité et capteur. */
    public void modifier(Patient p) {
        jdbc.sql("UPDATE patient SET nom = ?, prenom = ?, date_naissance = ?, telephone = ?, adresse = ?, capteur_id = ? WHERE id = ?")
                .params(p.nom(), p.prenom(), p.dateNaissance(), p.telephone(), p.adresse(), p.capteurId(), p.id())
                .update();
    }

    /** PAT-05 : un seul référent par patient. */
    public void affecter(UUID patientId, UUID medecinId) {
        jdbc.sql("UPDATE patient SET medecin_id = ? WHERE id = ?").params(medecinId, patientId).update();
    }

    /** PAT-06 : désactivé, jamais supprimé. */
    public void desactiver(UUID patientId) {
        jdbc.sql("UPDATE patient SET actif = FALSE WHERE id = ?").param(patientId).update();
    }

    public boolean capteurUtiliseParUnAutre(String capteurId, UUID patientId) {
        return jdbc.sql("SELECT COUNT(*) FROM patient WHERE capteur_id = ? AND id <> ?")
                .params(capteurId, patientId).query(Long.class).single() > 0;
    }

    /** Antécédents et allergies ; null = inchangé. */
    public void majInformations(UUID patientId, String antecedents, String allergies, Instant date) {
        int lignes = jdbc.sql("""
                        UPDATE informations_medicales SET antecedents = COALESCE(:a, antecedents),
                          allergies = COALESCE(:l, allergies), mis_a_jour_le = :d WHERE patient_id = :p""")
                .param("p", patientId).param("a", antecedents).param("l", allergies).param("d", utc(date))
                .update();
        if (lignes == 0) {
            jdbc.sql("INSERT INTO informations_medicales (patient_id, antecedents, allergies, mis_a_jour_le) VALUES (?, ?, ?, ?)")
                    .params(patientId, antecedents == null ? "" : antecedents, allergies == null ? "" : allergies, utc(date))
                    .update();
        }
    }

    public void insererTraitement(UUID patientId, Traitement t) {
        jdbc.sql("INSERT INTO traitement (id, patient_id, medicament, dose, frequence, debut, fin) VALUES (?, ?, ?, ?, ?, ?, ?)")
                .params(t.id(), patientId, t.medicament(), t.dose(), t.frequence(), t.debut(), t.fin())
                .update();
    }

    /** Faux si le traitement n'est pas celui de ce patient. */
    public boolean modifierTraitement(UUID patientId, Traitement t) {
        return jdbc.sql("UPDATE traitement SET medicament = ?, dose = ?, frequence = ?, debut = ?, fin = ? WHERE id = ? AND patient_id = ?")
                .params(t.medicament(), t.dose(), t.frequence(), t.debut(), t.fin(), t.id(), patientId)
                .update() == 1;
    }

    /** PAT-14 : ajout seulement. */
    public void insererModification(ModificationFiche m) {
        jdbc.sql("INSERT INTO modification_fiche (id, patient_id, medecin_id, date, resume, aucun_changement, alerte_id) VALUES (?, ?, ?, ?, ?, ?, ?)")
                .params(m.id(), m.patientId(), m.medecinId(), utc(m.date()), m.resume(), m.aucunChangement(), m.alerteId())
                .update();
    }

    public List<ModificationFiche> historique(UUID patientId) {
        return jdbc.sql("""
                        SELECT id, patient_id, medecin_id, date, resume, aucun_changement, alerte_id
                        FROM modification_fiche WHERE patient_id = ? ORDER BY date DESC, id""")
                .param(patientId)
                .query((rs, n) -> new ModificationFiche(rs.getObject("id", UUID.class), rs.getObject("patient_id", UUID.class),
                        rs.getObject("medecin_id", UUID.class), instant(rs.getObject("date", OffsetDateTime.class)),
                        rs.getString("resume"), rs.getBoolean("aucun_changement"), rs.getObject("alerte_id", UUID.class)))
                .list();
    }

    /** Patients actifs d'un médecin, triés par nom puis prénom (PAT-03). */
    public List<Patient> lister(UUID medecinId, String recherche, int page, int taille) {
        return jdbc.sql("SELECT " + COLONNES + FILTRE_LISTE + " ORDER BY nom, prenom, id LIMIT :taille OFFSET :debut")
                .param("medecin", medecinId)
                .param("motif", motif(recherche))
                .param("taille", taille)
                .param("debut", (long) page * taille)
                .query(PatientRepository::lire).list();
    }

    public long compter(UUID medecinId, String recherche) {
        return jdbc.sql("SELECT COUNT(*)" + FILTRE_LISTE)
                .param("medecin", medecinId)
                .param("motif", motif(recherche))
                .query(Long.class).single();
    }

    /** Fiche médicale ; vide (et sans date) si rien n'a encore été saisi (PAT-13). */
    public FicheMedicale ficheMedicale(UUID patientId) {
        List<Traitement> traitements = jdbc.sql("""
                        SELECT id, medicament, dose, frequence, debut, fin FROM traitement
                        WHERE patient_id = ? ORDER BY debut, medicament""")
                .param(patientId)
                .query((rs, n) -> new Traitement(rs.getObject("id", UUID.class), rs.getString("medicament"),
                        rs.getString("dose"), rs.getString("frequence"), rs.getObject("debut", LocalDate.class),
                        rs.getObject("fin", LocalDate.class)))
                .list();
        return jdbc.sql("SELECT antecedents, allergies, mis_a_jour_le FROM informations_medicales WHERE patient_id = ?")
                .param(patientId)
                .query((rs, n) -> new FicheMedicale(traitements, rs.getString("antecedents"), rs.getString("allergies"),
                        instant(rs.getObject("mis_a_jour_le", OffsetDateTime.class))))
                .optional()
                .orElse(new FicheMedicale(traitements, "", "", null));
    }

    /** Patient actif d'un capteur avec le téléphone de son référent (PAT-07). */
    public Optional<ReferentCapteur> referentParCapteur(String capteurId) {
        return jdbc.sql("""
                        SELECT p.id, p.medecin_id, m.telephone, p.nom, p.prenom, p.adresse
                        FROM patient p JOIN medecin m ON m.id = p.medecin_id
                        WHERE p.capteur_id = ? AND p.actif = TRUE""")
                .param(capteurId)
                .query((rs, n) -> new ReferentCapteur(rs.getObject("id", UUID.class),
                        rs.getObject("medecin_id", UUID.class), rs.getString("telephone"), rs.getString("nom"),
                        rs.getString("prenom"), rs.getString("adresse")))
                .optional();
    }

    private static String motif(String recherche) {
        if (recherche == null || recherche.isBlank()) {
            return null;
        }
        String echappe = recherche.strip().toLowerCase()
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + echappe + "%";
    }

    private static Patient lire(ResultSet rs, int ligne) throws SQLException {
        return new Patient(rs.getObject("id", UUID.class), rs.getString("nom"), rs.getString("prenom"),
                rs.getObject("date_naissance", LocalDate.class), rs.getString("telephone"), rs.getString("adresse"),
                rs.getString("capteur_id"), rs.getObject("medecin_id", UUID.class), rs.getBoolean("actif"),
                instant(rs.getObject("cree_le", OffsetDateTime.class)));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Instant instant(OffsetDateTime date) {
        return date == null ? null : date.toInstant();
    }
}
