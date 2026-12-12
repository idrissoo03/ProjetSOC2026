package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClientMemoire;
import tn.enicarthage.hopital.orchestrateur.client.PatientsClient;
import tn.enicarthage.hopital.orchestrateur.client.ServiceAmbulanceSimule;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/** Escalade Critique (phase 2 section 3, ORC-09) avec paliers de démonstration à 1 puis 2 minutes. */
@SpringBootTest(properties = {"orchestrateur.escalade.planifiee=false", "orchestrateur.escalade.critique-minutes=1,2"})
@ActiveProfiles("mock")
class EscaladeTest {

    @Autowired private Escalade escalade;
    @Autowired private ServiceAmbulanceSimule ambulance;
    @MockitoSpyBean private AlertesClientMemoire alertes;
    @MockitoBean private PatientsClient patients;
    @MockitoBean private Clock horloge;
    @MockitoBean private tn.enicarthage.hopital.orchestrateur.client.ConstantesClient constantes;

    private final UUID medecin = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();
    private Alerte alerte;
    private Instant heure;

    @BeforeEach
    void alerteCritiqueOuverte() {
        Evaluation e = alertes.enregistrerEvaluation(new EvaluationEntree(patient, medecin, Instant.now(),
                List.of(new PointsConstante("saturation", 85, 3)), 9, Niveau.CRITIQUE, false, "Saturation 85 %"));
        alerte = alertes.creerAlerte(e.id()).orElseThrow();
        when(horloge.instant()).thenAnswer(i -> heure);
        when(patients.telephoneMedecin(medecin)).thenReturn("+21620000001");
        when(patients.patientDuMedecin(medecin, patient)).thenReturn(
                new PatientSuivi(patient, medecin, "CAPT-9", "Trabelsi", "Mohamed", "+21620000009", "12 rue de Carthage, Tunis"));
        when(patients.medecinDeGarde()).thenReturn(Optional.of(new MedecinGarde(UUID.randomUUID(), "+21620000002")));
    }

    @AfterEach
    void raz() {
        reset(alertes);
    }

    @Test
    void chaquePalierUneSeuleFoisAuBonMoment() {
        aPlus(30);
        escalade.verifier();
        verify(alertes, never()).escaladerAlerte(eq(alerte.id()), anyInt());

        aPlus(61);
        escalade.verifier();
        escalade.verifier();
        verify(alertes, times(1)).escaladerAlerte(alerte.id(), 1);
        assertThat(types()).containsExactlyInAnyOrder(TypeNotification.RELANCE_MEDECIN, TypeNotification.TRANSMISSION_GARDE);
        // I12, NFR-11 : textes de la phase 1 section 10, initiale du prénom seulement
        assertThat(alertes.notifications(alerte.id())).extracting(Notification::contenu).containsExactlyInAnyOrder(
                "Alerte critique non traitée depuis 1 min : patient M. Trabelsi. Transmise au médecin de garde.",
                "Alerte critique transmise : patient M. Trabelsi. Le médecin référent n'a pas répondu. Ouvrez le tableau de bord.");

        aPlus(121);
        escalade.verifier();
        escalade.verifier();
        verify(alertes, times(1)).escaladerAlerte(alerte.id(), 2);
        assertThat(types()).filteredOn(t -> t == TypeNotification.AMBULANCE).hasSize(1);
        assertThat(ambulance.demandes()).filteredOn(d -> d.alerteId().equals(alerte.id())).singleElement()
                .satisfies(d -> assertThat(d.adresse()).isEqualTo("12 rue de Carthage, Tunis"));
    }

    @Test
    void etatAmelioreEtCapteurActifSuspendentLePalier() {
        stable(false);
        aPlus(61);
        escalade.verifier();
        verify(alertes, never()).escaladerAlerte(eq(alerte.id()), anyInt());
        assertThat(types()).isEmpty();
    }

    @Test
    void etatAmelioreMaisCapteurSilencieuxLePalierALieu() {
        stable(true);
        aPlus(61);
        escalade.verifier();
        verify(alertes, times(1)).escaladerAlerte(alerte.id(), 1);
    }

    /** ORC-10 : dernière évaluation STABLE après l'alerte, capteur silencieux ou non. */
    private void stable(boolean silencieux) {
        alertes.enregistrerEvaluation(new EvaluationEntree(patient, medecin, Instant.now().plusSeconds(30),
                List.of(new PointsConstante("saturation", 97, 0)), 0, Niveau.STABLE, false, "Stable"));
        when(constantes.statutCapteur("CAPT-9")).thenReturn(new StatutCapteur("CAPT-9", silencieux, Instant.now()));
    }

    @Test
    void rienApresUneDecision() {
        alertes.deciderAlerte(alerte.id(), DecisionAlerte.RENDEZ_VOUS_PLANIFIE, null);
        aPlus(300);
        escalade.verifier();
        verify(alertes, never()).escaladerAlerte(eq(alerte.id()), anyInt());
        assertThat(types()).isEmpty();
    }

    @Test
    void rienPendantLaPauseDUnAppel() {
        alertes.suspendreEscalade(alerte.id());
        aPlus(90);
        escalade.verifier();
        verify(alertes, never()).escaladerAlerte(eq(alerte.id()), anyInt());
    }

    @Test
    void palierDejaAtteintNeRefaitRien() {
        Alerte relue = alerte; // lecture d'avant le palier : un autre passage l'a déjà exécuté
        alertes.escaladerAlerte(alerte.id(), 1);
        doReturn(List.of(relue)).when(alertes).alertes(null, StatutAlerte.OUVERTE);
        aPlus(61);
        escalade.verifier();
        assertThat(types()).isEmpty();
        verify(patients, never()).medecinDeGarde();
    }

    private void aPlus(long secondes) {
        heure = alerte.creeLe().plus(Duration.ofSeconds(secondes));
    }

    private List<TypeNotification> types() {
        return alertes.notifications(alerte.id()).stream().map(Notification::type).toList();
    }
}
