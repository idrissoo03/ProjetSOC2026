package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import tn.enicarthage.hopital.orchestrateur.FauxServeur.Reponse;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousSoapClient;
import tn.enicarthage.hopital.orchestrateur.domaine.FormeRendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.RendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException;

/**
 * Contrat SOAP de Rendez-vous (phase 2 section 8) : ProposerPremierCreneau et CreerRendezVous, fautes
 * FauteRendezVous, 2 s et un seul nouvel essai, X-Correlation-Id. Les messages sont validés contre rdv.xsd.
 */
class RendezVousSoapClientTest {

    private static final String NS = "http://enicarthage.tn/hopital/rdv/v1";
    private static final UUID MEDECIN = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID PATIENT = UUID.fromString("a0000000-0000-4000-8000-000000000001");

    private final FauxServeur serveur = new FauxServeur();
    private final RendezVousSoapClient client;

    RendezVousSoapClientTest() throws Exception {
        client = new RendezVousSoapClient(serveur.url() + "/ws");
    }

    @AfterEach
    void fermer() {
        serveur.close();
        MDC.clear();
    }

    @Test
    void proposerPremierCreneauEnvoieLaRequeteDuContrat() {
        MDC.put("correlationId", "corr-rdv-9");
        serveur.reponse = r -> Reponse.xml(200, enveloppe("<r:ProposerPremierCreneauReponse xmlns:r='" + NS + "'><r:creneau>"
                + "<r:debut>2026-12-07T15:20:00Z</r:debut><r:fin>2026-12-07T15:40:00Z</r:fin><r:urgence>true</r:urgence>"
                + "</r:creneau></r:ProposerPremierCreneauReponse>"));

        var creneau = client.proposerPremierCreneau(MEDECIN, 24, true).orElseThrow();

        assertThat(creneau.debut()).isEqualTo(Instant.parse("2026-12-07T15:20:00Z"));
        assertThat(creneau.urgence()).isTrue();
        assertThat(serveur.recues).singleElement().satisfies(r -> {
            assertThat(r.chemin()).isEqualTo("/ws");
            assertThat(r.correlationId()).isEqualTo("corr-rdv-9");
            assertThat(r.corps()).contains("ProposerPremierCreneauRequete", NS, "<ns2:medecinId>" + MEDECIN,
                    "<ns2:delaiMaxHeures>24</ns2:delaiMaxHeures>", "<ns2:urgence>true</ns2:urgence>");
        });
    }

    @Test
    void reponseSansCreneauDonneVide() {
        serveur.reponse = r -> Reponse.xml(200, enveloppe("<r:ProposerPremierCreneauReponse xmlns:r='" + NS + "'/>"));
        assertThat(client.proposerPremierCreneau(MEDECIN, 24, false)).isEmpty();
    }

    @Test
    void creerRendezVousRenvoieLeRendezVousCree() {
        UUID id = UUID.randomUUID();
        serveur.reponse = r -> Reponse.xml(200, enveloppe("<r:CreerRendezVousReponse xmlns:r='" + NS + "'><r:rendezVous>"
                + "<r:id>" + id + "</r:id><r:medecinId>" + MEDECIN + "</r:medecinId><r:patientId>" + PATIENT + "</r:patientId>"
                + "<r:debut>2026-12-07T08:00:00Z</r:debut><r:fin>2026-12-07T08:20:00Z</r:fin><r:forme>PRESENTIEL</r:forme>"
                + "<r:motif>Niveau urgent</r:motif><r:urgence>false</r:urgence><r:statut>PLANIFIE</r:statut>"
                + "</r:rendezVous></r:CreerRendezVousReponse>"));

        RendezVous rdv = client.creerRendezVous(MEDECIN, PATIENT, Instant.parse("2026-12-07T08:00:00Z"),
                FormeRendezVous.PRESENTIEL, "Niveau urgent");

        assertThat(rdv.id()).isEqualTo(id);
        assertThat(rdv.forme()).isEqualTo(FormeRendezVous.PRESENTIEL);
        assertThat(rdv.statut()).isEqualTo("PLANIFIE");
        assertThat(serveur.recues).singleElement().satisfies(r -> assertThat(r.corps())
                .contains("CreerRendezVousRequete", "<ns2:debut>2026-12-07T08:00:00.000Z</ns2:debut>",
                        "<ns2:forme>PRESENTIEL</ns2:forme>"));
    }

    @Test
    void fauteCreneauOccupeDevientUneMetierExceptionSansNouvelEssai() {
        serveur.reponse = r -> Reponse.xml(500, faute("CRENEAU_OCCUPE", "Ce créneau vient d'être pris."));

        assertThatThrownBy(() -> client.creerRendezVous(MEDECIN, PATIENT, Instant.parse("2026-12-07T08:00:00Z"),
                FormeRendezVous.PRESENTIEL, "Niveau urgent"))
                .isInstanceOf(MetierException.class)
                .isNotInstanceOf(ServiceIndisponibleException.class)
                .hasMessage("Ce créneau vient d'être pris.")
                .extracting(e -> ((MetierException) e).code()).isEqualTo("CRENEAU_OCCUPE");
        assertThat(serveur.recues).hasSize(1);
    }

    @Test
    void fautePatientNonSuivi() {
        serveur.reponse = r -> Reponse.xml(500, faute("PATIENT_NON_SUIVI", "Ce patient n'est pas suivi par ce médecin."));
        assertThatThrownBy(() -> client.creerRendezVous(MEDECIN, PATIENT, Instant.parse("2026-12-07T08:00:00Z"),
                FormeRendezVous.TELECONSULTATION, "Suivi"))
                .extracting(e -> ((MetierException) e).code()).isEqualTo("PATIENT_NON_SUIVI");
    }

    @Test
    void reponse503SansFauteReessayeeUneFoisPuisServiceIndisponible() {
        serveur.reponse = r -> Reponse.json(503, "{}");
        assertThatThrownBy(() -> client.proposerPremierCreneau(MEDECIN, 24, false))
                .isInstanceOf(ServiceIndisponibleException.class).hasMessageContaining("Rendez-vous");
        assertThat(serveur.recues).hasSize(2);
        assertThat(serveur.recues.get(0).correlationId()).isEqualTo(serveur.recues.get(1).correlationId());
    }

    @Test
    void consulterAgendaDUnPatientRenvoieSesRendezVous() {
        MDC.put("correlationId", "corr-agenda");
        serveur.reponse = r -> Reponse.xml(200, enveloppe("<r:ConsulterAgendaReponse xmlns:r='" + NS + "'>"
                + rendezVous(UUID.randomUUID(), "2026-12-07T08:00:00Z", "PLANIFIE")
                + rendezVous(UUID.randomUUID(), "2026-12-08T09:00:00Z", "ANNULE")
                + "</r:ConsulterAgendaReponse>"));

        var agenda = client.consulterAgenda(null, PATIENT, Instant.parse("2026-12-05T00:00:00Z"),
                Instant.parse("2026-12-12T00:00:00Z"));

        assertThat(agenda).extracting(RendezVous::statut).containsExactly("PLANIFIE", "ANNULE");
        assertThat(agenda.get(0).debut()).isEqualTo(Instant.parse("2026-12-07T08:00:00Z"));
        assertThat(serveur.recues).singleElement().satisfies(r -> {
            assertThat(r.correlationId()).isEqualTo("corr-agenda");
            assertThat(r.corps()).contains("ConsulterAgendaRequete", "<ns2:patientId>" + PATIENT,
                    "<ns2:debut>2026-12-05T00:00:00.000Z</ns2:debut>").doesNotContain("medecinId");
        });
    }

    @Test
    void consulterAgendaEstUneLectureReessayeeUneFois() {
        serveur.reponse = r -> Reponse.json(503, "{}");
        assertThatThrownBy(() -> client.consulterAgenda(MEDECIN, null, Instant.now(), Instant.now().plusSeconds(3600)))
                .isInstanceOf(ServiceIndisponibleException.class);
        assertThat(serveur.recues).hasSize(2);
    }

    @Test
    void creerRendezVousEnEchecNEstPasRejoue() {
        serveur.reponse = r -> Reponse.json(503, "{}");
        assertThatThrownBy(() -> client.creerRendezVous(MEDECIN, PATIENT, Instant.parse("2026-12-07T08:00:00Z"),
                FormeRendezVous.PRESENTIEL, "Niveau urgent"))
                .isInstanceOf(ServiceIndisponibleException.class);
        assertThat(serveur.recues).hasSize(1);
    }

    @Test
    void serviceTropLentInterrompuApresDeuxSecondes() {
        serveur.reponse = r -> Reponse.lente(3_000);
        long debut = System.nanoTime();
        assertThatThrownBy(() -> client.proposerPremierCreneau(MEDECIN, 24, false))
                .isInstanceOf(ServiceIndisponibleException.class);
        assertThat(System.nanoTime() - debut).isLessThan(5_900_000_000L);
        assertThat(serveur.recues).hasSize(2);
    }

    private static String rendezVous(UUID id, String debut, String statut) {
        return "<r:rendezVous><r:id>" + id + "</r:id><r:medecinId>" + MEDECIN + "</r:medecinId><r:patientId>" + PATIENT
                + "</r:patientId><r:debut>" + debut + "</r:debut><r:fin>" + debut + "</r:fin><r:forme>PRESENTIEL</r:forme>"
                + "<r:motif>Suivi</r:motif><r:urgence>false</r:urgence><r:statut>" + statut + "</r:statut></r:rendezVous>";
    }

    private static String enveloppe(String corps) {
        return "<e:Envelope xmlns:e='http://schemas.xmlsoap.org/soap/envelope/'><e:Body>" + corps + "</e:Body></e:Envelope>";
    }

    /** Faute telle que Rendez-vous l'écrit (TraductionFautes) : détail FauteRendezVous avec code et message. */
    private static String faute(String code, String message) {
        return enveloppe("<e:Fault><faultcode>e:Client</faultcode><faultstring xml:lang='fr'>" + message + "</faultstring>"
                + "<detail><r:FauteRendezVous xmlns:r='" + NS + "'><r:code>" + code + "</r:code><r:message>" + message
                + "</r:message></r:FauteRendezVous></detail></e:Fault>");
    }
}
