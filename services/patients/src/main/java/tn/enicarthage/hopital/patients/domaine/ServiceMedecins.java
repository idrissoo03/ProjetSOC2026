package tn.enicarthage.hopital.patients.domaine;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Connexion des médecins (PAT-08) et médecin de garde (PAT-11, PAT-12). */
@Service
public class ServiceMedecins {

    private static final Logger LOG = LoggerFactory.getLogger(ServiceMedecins.class);

    private final MedecinRepository medecins;
    private final PasswordEncoder encodeur;
    /** Comparé quand le login est inconnu, pour que la réponse prenne le même temps. */
    private final String hashFactice;

    public ServiceMedecins(MedecinRepository medecins, PasswordEncoder encodeur) {
        this.medecins = medecins;
        this.encodeur = encodeur;
        this.hashFactice = encodeur.encode(UUID.randomUUID().toString());
    }

    /** Login inconnu et mot de passe faux donnent la même erreur ; rien n'est journalisé du mot de passe. */
    public Medecin connecter(String login, String motDePasse) {
        Medecin medecin = medecins.parLogin(login).orElse(null);
        boolean correct = encodeur.matches(motDePasse, medecin == null ? hashFactice : medecin.motDePasseHash());
        if (medecin == null || !correct) {
            LOG.warn("Connexion refusée : identifiants incorrects.");
            throw ErreurMetier.identifiantsIncorrects();
        }
        LOG.info("Connexion du médecin {} ({}).", medecin.id(), medecin.role());
        return medecin;
    }

    public Medecin parId(java.util.UUID id) {
        return medecins.parId(id).orElseThrow(() ->
                new ErreurMetier(ErreurMetier.MEDECIN_INTROUVABLE, "Médecin introuvable."));
    }

    public Medecin deGarde() {
        return medecins.deGarde().orElseThrow(() ->
                new ErreurMetier(ErreurMetier.MEDECIN_INTROUVABLE, "Aucun médecin de garde n'est enregistré."));
    }
}
