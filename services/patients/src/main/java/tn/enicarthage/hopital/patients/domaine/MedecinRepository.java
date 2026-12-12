package tn.enicarthage.hopital.patients.domaine;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Accès à la table {@code medecin} de patients_db. */
@Repository
public class MedecinRepository {

    private static final String COLONNES = "id, nom, prenom, login, mot_de_passe_hash, telephone, role";

    private final JdbcClient jdbc;

    public MedecinRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Medecin> parLogin(String login) {
        return jdbc.sql("SELECT " + COLONNES + " FROM medecin WHERE login = ?")
                .param(login).query(MedecinRepository::lire).optional();
    }

    public Optional<Medecin> parId(UUID id) {
        return jdbc.sql("SELECT " + COLONNES + " FROM medecin WHERE id = ?")
                .param(id).query(MedecinRepository::lire).optional();
    }

    /** Premier médecin de garde par ordre alphabétique : un seul compte prévu (phase 2 section 16, point 14). */
    public Optional<Medecin> deGarde() {
        return jdbc.sql("SELECT " + COLONNES + " FROM medecin WHERE role = 'GARDE' ORDER BY nom, prenom, id")
                .query(MedecinRepository::lire).stream().findFirst();
    }

    private static Medecin lire(ResultSet rs, int ligne) throws SQLException {
        return new Medecin(rs.getObject("id", UUID.class), rs.getString("nom"), rs.getString("prenom"),
                rs.getString("login"), rs.getString("mot_de_passe_hash"), rs.getString("telephone"),
                Role.valueOf(rs.getString("role")));
    }
}
