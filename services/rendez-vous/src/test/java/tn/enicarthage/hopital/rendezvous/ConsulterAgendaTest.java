package tn.enicarthage.hopital.rendezvous;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.clientOrSenderFault;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;
import static org.springframework.ws.test.server.ResponseMatchers.validPayload;
import static org.springframework.ws.test.server.ResponseMatchers.xpath;

import java.io.StringReader;
import java.util.Map;
import java.util.UUID;
import javax.xml.transform.stream.StreamSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** ConsulterAgenda (RDV-06, phase 2 section 8) : agenda d'un médecin ou rendez-vous d'un patient sur une période. */
@SpringBootTest
@Testcontainers
class ConsulterAgendaTest {

    private static final Map<String, String> NS = Map.of("r", "http://enicarthage.tn/hopital/rdv/v1");
    private static final FileSystemResource XSD = new FileSystemResource("../../contracts/soap/rdv.xsd");

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private ApplicationContext contexte;

    @Autowired
    private JdbcTemplate jdbc;

    private MockWebServiceClient soap;
    private final String medecin = UUID.randomUUID().toString();
    private final String autreMedecin = UUID.randomUUID().toString();
    private final String patient = UUID.randomUUID().toString();

    @BeforeEach
    void agenda() {
        soap = MockWebServiceClient.createClient(contexte);
        // Inséré dans le désordre : la réponse doit être triée par début.
        inserer(medecin, patient, "2026-12-08T09:00:00Z", "PLANIFIE", "TELECONSULTATION");
        inserer(medecin, patient, "2026-12-07T08:00:00Z", "PLANIFIE", "PRESENTIEL");
        inserer(medecin, UUID.randomUUID().toString(), "2026-12-07T08:20:00Z", "ANNULE", "PRESENTIEL");
        inserer(autreMedecin, patient, "2026-12-09T10:00:00Z", "PLANIFIE", "URGENCES");
        inserer(medecin, patient, "2026-12-20T08:00:00Z", "PLANIFIE", "PRESENTIEL"); // hors période
    }

    @Test
    void rendezVousDUnPatientTriesParDebutTousMedecins() throws Exception {
        soap.sendRequest(withPayload(requete(null, patient, "2026-12-07T00:00:00Z", "2026-12-14T00:00:00Z")))
                .andExpect(noFault())
                .andExpect(validPayload(XSD))
                .andExpect(xpath("count(//r:rendezVous)", NS).evaluatesTo(3))
                .andExpect(xpath("//r:rendezVous[1]/r:debut", NS).evaluatesTo("2026-12-07T08:00:00.000Z"))
                .andExpect(xpath("//r:rendezVous[2]/r:forme", NS).evaluatesTo("TELECONSULTATION"))
                .andExpect(xpath("//r:rendezVous[3]/r:medecinId", NS).evaluatesTo(autreMedecin));
    }

    @Test
    void agendaDUnMedecinAvecTousLesStatuts() {
        soap.sendRequest(withPayload(requete(medecin, null, "2026-12-07T00:00:00Z", "2026-12-14T00:00:00Z")))
                .andExpect(noFault())
                .andExpect(xpath("count(//r:rendezVous)", NS).evaluatesTo(3))
                .andExpect(xpath("//r:rendezVous[2]/r:statut", NS).evaluatesTo("ANNULE"));
    }

    @Test
    void medecinEtPatientEnsembleEtFinExclue() {
        soap.sendRequest(withPayload(requete(medecin, patient, "2026-12-07T08:00:00Z", "2026-12-08T09:00:00Z")))
                .andExpect(noFault())
                .andExpect(xpath("count(//r:rendezVous)", NS).evaluatesTo(1))
                .andExpect(xpath("//r:rendezVous[1]/r:debut", NS).evaluatesTo("2026-12-07T08:00:00.000Z"));
    }

    @Test
    void periodeVideDonneUneReponseSansRendezVous() throws Exception {
        soap.sendRequest(withPayload(requete(null, UUID.randomUUID().toString(), "2026-12-07T00:00:00Z", "2026-12-14T00:00:00Z")))
                .andExpect(noFault())
                .andExpect(validPayload(XSD))
                .andExpect(xpath("count(//r:rendezVous)", NS).evaluatesTo(0));
    }

    @Test
    void sansMedecinNiPatientDonneDonneesInvalides() {
        soap.sendRequest(withPayload(requete(null, null, "2026-12-07T00:00:00Z", "2026-12-14T00:00:00Z")))
                .andExpect(clientOrSenderFault())
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("DONNEES_INVALIDES"));
    }

    @Test
    void finAvantDebutDonneDonneesInvalides() {
        soap.sendRequest(withPayload(requete(medecin, null, "2026-12-14T00:00:00Z", "2026-12-07T00:00:00Z")))
                .andExpect(clientOrSenderFault())
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("DONNEES_INVALIDES"));
    }

    private void inserer(String medecinId, String patientId, String debut, String statut, String forme) {
        jdbc.update("""
                INSERT INTO rendez_vous (id, medecin_id, patient_id, debut, fin, forme, motif, urgence, statut, cree_le)
                VALUES (?::uuid, ?::uuid, ?::uuid, ?::timestamptz, ?::timestamptz + interval '20 minutes', ?, 'Suivi', false, ?, now())""",
                UUID.randomUUID().toString(), medecinId, patientId, debut, debut, forme, statut);
    }

    private static StreamSource requete(String medecinId, String patientId, String debut, String fin) {
        return new StreamSource(new StringReader("<r:ConsulterAgendaRequete xmlns:r='http://enicarthage.tn/hopital/rdv/v1'>"
                + (medecinId == null ? "" : "<r:medecinId>" + medecinId + "</r:medecinId>")
                + (patientId == null ? "" : "<r:patientId>" + patientId + "</r:patientId>")
                + "<r:debut>" + debut + "</r:debut><r:fin>" + fin + "</r:fin></r:ConsulterAgendaRequete>"));
    }
}
