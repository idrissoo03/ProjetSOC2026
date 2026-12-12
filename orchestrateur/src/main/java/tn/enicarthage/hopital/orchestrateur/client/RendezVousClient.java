package tn.enicarthage.hopital.orchestrateur.client;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tn.enicarthage.hopital.orchestrateur.domaine.Creneau;
import tn.enicarthage.hopital.orchestrateur.domaine.FormeRendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.RendezVous;

/**
 * Service Rendez-vous (contrat SOAP contracts/soap/rdv.xsd, phase 2 section 8). Implémentations :
 * {@link RendezVousSoapClient} (vrai service) et {@link RendezVousClientMemoire} (profil « mock »).
 * Fautes : MetierException avec le code du détail FauteRendezVous (CRENEAU_OCCUPE, PATIENT_NON_SUIVI,
 * DONNEES_INVALIDES).
 */
public interface RendezVousClient {

    /** ProposerPremierCreneau (RDV-02) : premier créneau libre dans le délai ; vide s'il n'y en a pas. */
    Optional<Creneau> proposerPremierCreneau(UUID medecinId, int delaiMaxHeures, boolean urgence);

    /**
     * ConsulterAgenda (RDV-06) : rendez-vous d'un médecin, d'un patient ou des deux (l'un au moins non null),
     * dont le début est dans [debut, fin), tous statuts, triés par début.
     */
    List<RendezVous> consulterAgenda(UUID medecinId, UUID patientId, Instant debut, Instant fin);

    /** DeplacerRendezVous (RDV-04). */
    RendezVous deplacerRendezVous(UUID medecinId, UUID rendezVousId, Instant debut);

    /** AnnulerRendezVous (RDV-05). */
    RendezVous annulerRendezVous(UUID medecinId, UUID rendezVousId, String motif);

    /** CreerRendezVous (RDV-03). */
    RendezVous creerRendezVous(UUID medecinId, UUID patientId, Instant debut, FormeRendezVous forme, String motif);
}
