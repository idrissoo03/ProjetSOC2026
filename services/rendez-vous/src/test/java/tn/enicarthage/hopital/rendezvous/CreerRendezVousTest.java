package tn.enicarthage.hopital.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.clientOrSenderFault;
import static org.springframework.ws.test.server.ResponseMatchers.noFault;
import static org.springframework.ws.test.server.ResponseMatchers.xpath;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.xml.transform.stream.StreamSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * CreerRendezVous : patient suivi (faute PatientNonSuivi, vérifiée auprès de Patients) et
 * double réservation (faute CreneauOccupe, phase 2 section 14).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
class CreerRendezVousTest {

    private static final Map<String, String> NS = Map.of("r", "http://enicarthage.tn/hopital/rdv/v1");
    private static final String MEDECIN = "11111111-1111-4111-8111-111111111111";
    private static final HttpServer PATIENTS = demarrerPatients();
    private static final List<String> APPELS = new CopyOnWriteArrayList<>();
    private static final List<String> SUIVIS = new CopyOnWriteArrayList<>();
    private static volatile int statutPatients;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private ApplicationContext contexte;

    @Autowired
    private JdbcTemplate jdbc;

    private MockWebServiceClient soap;
    private static int creneau;

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registre) {
        registre.add("rdv.patients-url", () -> "http://127.0.0.1:" + PATIENTS.getAddress().getPort());
    }

    @BeforeEach
    void preparer() {
        soap = MockWebServiceClient.createClient(contexte);
        APPELS.clear();
        SUIVIS.clear();
    }

    @AfterAll
    static void arreter() {
        PATIENTS.stop(0);
    }

    @Test
    void patientSuiviRendezVousCree() {
        statutPatients = 200;
        String patient = UUID.randomUUID().toString();
        soap.sendRequest(withPayload(creer(patient)))
                .andExpect(noFault())
                .andExpect(xpath("//r:rendezVous/r:statut", NS).evaluatesTo("PLANIFIE"));
        assertThat(APPELS).containsExactly("/patients/" + patient + " medecin=" + MEDECIN);
        assertThat(lignes(patient)).isEqualTo(1);
    }

    @Test
    void patientDUnAutreMedecin403DonnePatientNonSuivi() {
        statutPatients = 403;
        refuse(UUID.randomUUID().toString(), "PATIENT_NON_SUIVI", 1);
    }

    @Test
    void patientInconnu404DonnePatientNonSuivi() {
        statutPatients = 404;
        refuse(UUID.randomUUID().toString(), "PATIENT_NON_SUIVI", 1);
    }

    @Test
    void patientsEn5xxReessayeUneFoisPuisServiceIndisponible() {
        statutPatients = 503;
        refuse(UUID.randomUUID().toString(), "SERVICE_INDISPONIBLE", 2);
    }

    // --- Phase 2 section 14 : chevauchement de rendez-vous (RDV-03) ---

    @Test
    void memeCreneauDeuxFoisDonneCreneauOccupe() {
        statutPatients = 200;
        String debut = prochainCreneau();
        String premier = UUID.randomUUID().toString();
        String second = UUID.randomUUID().toString();

        soap.sendRequest(withPayload(creer(premier, debut))).andExpect(noFault());
        soap.sendRequest(withPayload(creer(second, debut)))
                .andExpect(clientOrSenderFault())
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("CRENEAU_OCCUPE"));

        assertThat(lignes(premier)).isEqualTo(1);
        assertThat(lignes(second)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM rendez_vous WHERE debut = ?::timestamptz AND statut = 'PLANIFIE'",
                Integer.class, debut)).isEqualTo(1);
    }

    // --- RDV-04, RDV-05 : déplacer et annuler ---

    @Test
    void deplacerPuisAnnulerLibereLeCreneauSansRienSupprimer() {
        statutPatients = 200;
        String patient = UUID.randomUUID().toString();
        String depart = prochainCreneau(), occupe = prochainCreneau(), libre = prochainCreneau();
        soap.sendRequest(withPayload(creer(patient, depart))).andExpect(noFault());
        soap.sendRequest(withPayload(creer(UUID.randomUUID().toString(), occupe))).andExpect(noFault());
        String id = jdbc.queryForObject("SELECT id::text FROM rendez_vous WHERE patient_id = ?::uuid", String.class, patient);

        soap.sendRequest(withPayload(requete("Deplacer", MEDECIN, id, "<r:debut>" + occupe + "</r:debut>")))
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("CRENEAU_OCCUPE"));
        soap.sendRequest(withPayload(requete("Deplacer", UUID.randomUUID().toString(), id, "<r:debut>" + libre + "</r:debut>")))
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("RENDEZ_VOUS_INEXISTANT"));
        soap.sendRequest(withPayload(requete("Deplacer", MEDECIN, id, "<r:debut>" + libre + "</r:debut>")))
                .andExpect(noFault());
        soap.sendRequest(withPayload(creer(UUID.randomUUID().toString(), depart))).andExpect(noFault()); // libéré

        soap.sendRequest(withPayload(requete("Annuler", MEDECIN, id, "<r:motif> </r:motif>")))
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("DONNEES_INVALIDES"));
        soap.sendRequest(withPayload(requete("Annuler", MEDECIN, id, "<r:motif>Patient hospitalisé</r:motif>")))
                .andExpect(noFault())
                .andExpect(xpath("//r:rendezVous/r:statut", NS).evaluatesTo("ANNULE"));
        assertThat(jdbc.queryForObject("SELECT motif_annulation FROM rendez_vous WHERE id = ?::uuid", String.class, id))
                .isEqualTo("Patient hospitalisé");
        soap.sendRequest(withPayload(requete("Annuler", MEDECIN, id, "<r:motif>Encore</r:motif>")))
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo("DONNEES_INVALIDES"));
    }

    private static StreamSource requete(String operation, String medecin, String id, String reste) {
        return new StreamSource(new StringReader(("<r:%sRendezVousRequete xmlns:r=\"http://enicarthage.tn/hopital/rdv/v1\">"
                + "<r:medecinId>%s</r:medecinId><r:rendezVousId>%s</r:rendezVousId>%s</r:%sRendezVousRequete>")
                .formatted(operation, medecin, id, reste, operation)));
    }

    // --- Phase 2 section 11 : X-Correlation-Id transmis à Patients et écrit dans le journal JSON ---

    @Test
    void identifiantDeSuiviTransmisAPatientsEtJournalise(
            org.springframework.boot.test.system.CapturedOutput sortie,
            @org.springframework.boot.test.web.server.LocalServerPort int port) throws Exception {
        var http = java.net.http.HttpClient.newHttpClient();
        statutPatients = 200;
        var reponse = http.send(requeteSoap(port, "corr-rdv-1", UUID.randomUUID().toString()),
                java.net.http.HttpResponse.BodyHandlers.ofString());
        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("X-Correlation-Id")).hasValue("corr-rdv-1");

        statutPatients = 404;
        http.send(requeteSoap(port, "corr-rdv-2", UUID.randomUUID().toString()),
                java.net.http.HttpResponse.BodyHandlers.ofString());

        assertThat(SUIVIS).containsExactly("corr-rdv-1", "corr-rdv-2");
        assertThat(sortie.getOut().lines().filter(l -> l.contains("créé pour le patient"))).singleElement()
                .satisfies(l -> assertThat(l).startsWith("{\"timestamp\":")
                        .contains("\"service\":\"rendez-vous\"", "\"correlationId\":\"corr-rdv-1\""));
        assertThat(sortie.getOut().lines().filter(l -> l.contains("Faute PATIENT_NON_SUIVI"))).singleElement()
                .satisfies(l -> assertThat(l).contains("\"correlationId\":\"corr-rdv-2\""));
    }

    private static java.net.http.HttpRequest requeteSoap(int port, String suivi, String patient) throws Exception {
        var corps = new java.io.StringWriter();
        var transformeur = javax.xml.transform.TransformerFactory.newInstance().newTransformer();
        transformeur.setOutputProperty(javax.xml.transform.OutputKeys.OMIT_XML_DECLARATION, "yes");
        transformeur.transform(creer(patient), new javax.xml.transform.stream.StreamResult(corps));
        String enveloppe = "<e:Envelope xmlns:e=\"http://schemas.xmlsoap.org/soap/envelope/\"><e:Body>"
                + corps + "</e:Body></e:Envelope>";
        return java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/ws"))
                .header("Content-Type", "text/xml; charset=utf-8").header("X-Correlation-Id", suivi)
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(enveloppe)).build();
    }

    private void refuse(String patient, String code, int appels) {
        soap.sendRequest(withPayload(creer(patient)))
                .andExpect(clientOrSenderFault())
                .andExpect(xpath("//r:FauteRendezVous/r:code", NS).evaluatesTo(code));
        assertThat(APPELS).hasSize(appels);
        assertThat(lignes(patient)).isZero(); // aucun rendez-vous enregistré
    }

    private int lignes(String patient) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM rendez_vous WHERE patient_id = ?::uuid", Integer.class, patient);
    }

    /** Un créneau différent à chaque appel, un lundi dans au moins une semaine, à partir de 09:00 heure de Tunis. */
    private static StreamSource creer(String patient) {
        return creer(patient, prochainCreneau());
    }

    private static String prochainCreneau() {
        ZoneId tunis = ZoneId.of("Africa/Tunis");
        LocalDate lundi = LocalDate.now(tunis).plusWeeks(1).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        return ZonedDateTime.of(lundi, LocalTime.of(9, 0).plusMinutes(20L * creneau++), tunis).toInstant().toString();
    }

    private static StreamSource creer(String patient, String debut) {
        return new StreamSource(new StringReader("""
                <r:CreerRendezVousRequete xmlns:r="http://enicarthage.tn/hopital/rdv/v1">
                  <r:medecinId>%s</r:medecinId><r:patientId>%s</r:patientId><r:debut>%s</r:debut>
                  <r:forme>PRESENTIEL</r:forme><r:motif>Bilan</r:motif>
                </r:CreerRendezVousRequete>""".formatted(MEDECIN, patient, debut)));
    }

    private static HttpServer demarrerPatients() {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            serveur.createContext("/", echange -> {
                APPELS.add(echange.getRequestURI().getPath() + " medecin="
                        + echange.getRequestHeaders().getFirst("X-Medecin-Id"));
                SUIVIS.add(String.valueOf(echange.getRequestHeaders().getFirst("X-Correlation-Id")));
                echange.sendResponseHeaders(statutPatients, -1);
                echange.close();
            });
            serveur.start();
            return serveur;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
