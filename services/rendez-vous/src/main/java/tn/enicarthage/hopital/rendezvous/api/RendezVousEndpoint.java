package tn.enicarthage.hopital.rendezvous.api;

import java.time.OffsetDateTime;
import java.util.GregorianCalendar;
import java.util.UUID;
import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import org.springframework.ws.server.endpoint.annotation.*;
import tn.enicarthage.hopital.rendezvous.client.ClientPatients;
import tn.enicarthage.hopital.rendezvous.domaine.*;
import tn.enicarthage.hopital.rendezvous.soap.*;

@Endpoint
public class RendezVousEndpoint {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(RendezVousEndpoint.class);
    private static final String NS = "http://enicarthage.tn/hopital/rdv/v1";
    private final Agenda agenda;
    private final ClientPatients patients;

    public RendezVousEndpoint(Agenda agenda, ClientPatients patients) {
        this.agenda = agenda;
        this.patients = patients;
    }

    @PayloadRoot(namespace = NS, localPart = "ProposerPremierCreneauRequete")
    @ResponsePayload
    public ProposerPremierCreneauReponse proposer(@RequestPayload ProposerPremierCreneauRequete requete) {
        var reponse = new ProposerPremierCreneauReponse();
        agenda.premierLibre(uuid(requete.getMedecinId()), requete.getDelaiMaxHeures(), requete.isUrgence())
                .ifPresent(c -> {
                    var creneau = new Creneau();
                    creneau.setDebut(xml(c.debut()));
                    creneau.setFin(xml(c.fin()));
                    creneau.setUrgence(c.urgence());
                    reponse.setCreneau(creneau);
                });
        return reponse;
    }

    @PayloadRoot(namespace = NS, localPart = "CreerRendezVousRequete")
    @ResponsePayload
    public CreerRendezVousReponse creer(@RequestPayload CreerRendezVousRequete requete) {
        if (requete.getDebut() == null || requete.getForme() == null
                || requete.getMotif() == null || requete.getMotif().isBlank()) {
            throw new FauteMetier("DONNEES_INVALIDES", "La date, la forme et le motif sont obligatoires.");
        }
        UUID medecinId = uuid(requete.getMedecinId());
        UUID patientId = uuid(requete.getPatientId());
        if (!patients.suitLePatient(medecinId, patientId)) {
            throw new FauteMetier("PATIENT_NON_SUIVI", "Ce patient n'est pas suivi par ce médecin.");
        }
        RendezVousEntite r = agenda.creer(medecinId, patientId,
                requete.getDebut().toGregorianCalendar().toInstant(),
                requete.getForme().value(), requete.getMotif());
        LOG.info("Rendez-vous {} créé pour le patient {} le {}.", r.id, r.patientId, r.debut);
        var reponse = new CreerRendezVousReponse();
        reponse.setRendezVous(soap(r));
        return reponse;
    }

    /** RDV-06 : agenda d'un médecin ou rendez-vous d'un patient sur une période. */
    @PayloadRoot(namespace = NS, localPart = "ConsulterAgendaRequete")
    @ResponsePayload
    public ConsulterAgendaReponse consulter(@RequestPayload ConsulterAgendaRequete requete) {
        UUID medecinId = requete.getMedecinId() == null ? null : uuid(requete.getMedecinId());
        UUID patientId = requete.getPatientId() == null ? null : uuid(requete.getPatientId());
        var trouves = agenda.consulter(medecinId, patientId,
                requete.getDebut() == null ? null : requete.getDebut().toGregorianCalendar().toInstant(),
                requete.getFin() == null ? null : requete.getFin().toGregorianCalendar().toInstant());
        var reponse = new ConsulterAgendaReponse();
        trouves.forEach(r -> reponse.getRendezVous().add(soap(r)));
        return reponse;
    }

    @PayloadRoot(namespace = NS, localPart = "DeplacerRendezVousRequete")
    @ResponsePayload
    public DeplacerRendezVousReponse deplacer(@RequestPayload DeplacerRendezVousRequete requete) {
        if (requete.getDebut() == null) {
            throw new FauteMetier("DONNEES_INVALIDES", "La nouvelle date est obligatoire.");
        }
        RendezVousEntite r = agenda.deplacer(uuid(requete.getMedecinId()), uuid(requete.getRendezVousId()),
                requete.getDebut().toGregorianCalendar().toInstant());
        LOG.info("Rendez-vous {} déplacé au {}.", r.id, r.debut);
        var reponse = new DeplacerRendezVousReponse();
        reponse.setRendezVous(soap(r));
        return reponse;
    }

    @PayloadRoot(namespace = NS, localPart = "AnnulerRendezVousRequete")
    @ResponsePayload
    public AnnulerRendezVousReponse annuler(@RequestPayload AnnulerRendezVousRequete requete) {
        RendezVousEntite r = agenda.annuler(uuid(requete.getMedecinId()), uuid(requete.getRendezVousId()), requete.getMotif());
        LOG.info("Rendez-vous {} annulé.", r.id);
        var reponse = new AnnulerRendezVousReponse();
        reponse.setRendezVous(soap(r));
        return reponse;
    }

    private static RendezVous soap(RendezVousEntite r) {
        var rdv = new RendezVous();
        rdv.setId(r.id.toString());
        rdv.setMedecinId(r.medecinId.toString());
        rdv.setPatientId(r.patientId.toString());
        rdv.setDebut(xml(r.debut));
        rdv.setFin(xml(r.fin));
        rdv.setForme(FormeRendezVous.fromValue(r.forme));
        rdv.setMotif(r.motif);
        rdv.setUrgence(r.urgence);
        rdv.setStatut(r.statut);
        return rdv;
    }

    private static UUID uuid(String texte) {
        try {
            return UUID.fromString(texte);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new FauteMetier("DONNEES_INVALIDES", "Identifiant invalide.");
        }
    }

    private static XMLGregorianCalendar xml(OffsetDateTime date) {
        try {
            return DatatypeFactory.newInstance()
                    .newXMLGregorianCalendar(GregorianCalendar.from(date.toZonedDateTime()));
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }
}
