package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClient;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClientMemoire;
import tn.enicarthage.hopital.orchestrateur.client.AlertesGraphQlClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousClientMemoire;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousSoapClient;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/** Profil « mock » : Alertes et Rendez-vous remplacés par des doublures en mémoire qui journalisent ce qu'elles reçoivent. */
@SpringBootTest
@ActiveProfiles("mock")
@ExtendWith(OutputCaptureExtension.class)
class ProfilMockTest {

    private static final UUID MEDECIN = UUID.randomUUID();
    private static final UUID PATIENT = UUID.randomUUID();

    @Autowired
    private AlertesClient alertes;

    @Autowired
    private RendezVousClient rendezVous;

    @Autowired
    private ApplicationContext contexte;

    @Test
    void lesDoubluresRemplacentLesVraisClients() {
        assertThat(alertes).isInstanceOf(AlertesClientMemoire.class);
        assertThat(rendezVous).isInstanceOf(RendezVousClientMemoire.class);
        assertThat(contexte.getBeansOfType(AlertesGraphQlClient.class)).isEmpty();
        assertThat(contexte.getBeansOfType(RendezVousSoapClient.class)).isEmpty();
    }

    @Test
    void alertesEnMemoireSuitLesReglesDuContratEtJournaliseCeQuElleRecoit(CapturedOutput sortie) {
        Evaluation critique = alertes.enregistrerEvaluation(evaluation(Niveau.CRITIQUE));
        Alerte alerte = alertes.creerAlerte(critique.id()).orElseThrow();

        assertThat(alertes.creerAlerte(alertes.enregistrerEvaluation(evaluation(Niveau.URGENT)).id())).isEmpty(); // ALE-03
        assertThat(alertes.escaladerAlerte(alerte.id(), 1).transmiseGardeLe()).isNotNull();
        assertThatThrownBy(() -> alertes.escaladerAlerte(alerte.id(), 1))
                .extracting(e -> ((MetierException) e).code()).isEqualTo("PALIER_DEJA_ATTEINT"); // NFR-13
        alertes.enregistrerNotification(new NotificationEntree(alerte.id(), TypeDestinataire.MEDECIN, "+21620000001",
                TypeNotification.ALERTE_MEDECIN, "Alerte critique", StatutNotification.ENVOYE));
        assertThat(alertes.alertes(MEDECIN, StatutAlerte.OUVERTE)).extracting(Alerte::id).containsExactly(alerte.id());
        assertThat(alertes.deciderAlerte(alerte.id(), DecisionAlerte.AMBULANCE_DEMANDEE, null).statut())
                .isEqualTo(StatutAlerte.DECIDEE);
        assertThat(alertes.alertes(MEDECIN, StatutAlerte.OUVERTE)).isEmpty();

        assertThat(sortie.getOut()).contains("[mock Alertes] creerAlerte reçu : evaluationId=" + critique.id(),
                "[mock Alertes] escaladerAlerte reçu : id=" + alerte.id() + ", palier=1",
                "[mock Alertes] enregistrerNotification reçu");
    }

    @Test
    void rendezVousEnMemoireProposeUnCreneauPuisRefuseLaDoubleReservation(CapturedOutput sortie) {
        Creneau creneau = rendezVous.proposerPremierCreneau(MEDECIN, 168, false).orElseThrow();
        assertThat(creneau.urgence()).isFalse();
        assertThat(java.time.Duration.between(creneau.debut(), creneau.fin())).hasMinutes(20);

        RendezVous rdv = rendezVous.creerRendezVous(MEDECIN, PATIENT, creneau.debut(), FormeRendezVous.PRESENTIEL, "Suivi");
        assertThat(rdv.statut()).isEqualTo("PLANIFIE");
        assertThatThrownBy(() -> rendezVous.creerRendezVous(MEDECIN, UUID.randomUUID(), creneau.debut(),
                FormeRendezVous.PRESENTIEL, "Autre"))
                .extracting(e -> ((MetierException) e).code()).isEqualTo("CRENEAU_OCCUPE");
        assertThat(rendezVous.proposerPremierCreneau(MEDECIN, 168, false)).hasValueSatisfying(
                suivant -> assertThat(suivant.debut()).isNotEqualTo(creneau.debut()));
        assertThat(rendezVous.proposerPremierCreneau(MEDECIN, 0, false)).isEmpty();

        assertThat(sortie.getOut()).contains("[mock Rendez-vous] ProposerPremierCreneau reçu : medecinId=" + MEDECIN,
                "[mock Rendez-vous] CreerRendezVous reçu");
    }

    private static EvaluationEntree evaluation(Niveau niveau) {
        return new EvaluationEntree(PATIENT, MEDECIN, Instant.now(), List.of(), 9, niveau, false, "test");
    }
}
