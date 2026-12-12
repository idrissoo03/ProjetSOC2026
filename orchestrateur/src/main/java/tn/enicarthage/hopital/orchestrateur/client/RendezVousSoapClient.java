package tn.enicarthage.hopital.orchestrateur.client;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.GregorianCalendar;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.WebServiceTransportException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.SoapFaultDetail;
import org.springframework.ws.soap.SoapFaultDetailElement;
import org.springframework.ws.soap.client.SoapFaultClientException;
import org.springframework.ws.transport.HeadersAwareSenderWebServiceConnection;
import org.springframework.ws.transport.context.TransportContext;
import org.springframework.ws.transport.context.TransportContextHolder;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;
import tn.enicarthage.hopital.orchestrateur.client.soap.AnnulerRendezVousReponse;
import tn.enicarthage.hopital.orchestrateur.client.soap.AnnulerRendezVousRequete;
import tn.enicarthage.hopital.orchestrateur.client.soap.ConsulterAgendaReponse;
import tn.enicarthage.hopital.orchestrateur.client.soap.DeplacerRendezVousReponse;
import tn.enicarthage.hopital.orchestrateur.client.soap.DeplacerRendezVousRequete;
import tn.enicarthage.hopital.orchestrateur.client.soap.ConsulterAgendaRequete;
import tn.enicarthage.hopital.orchestrateur.client.soap.CreerRendezVousReponse;
import tn.enicarthage.hopital.orchestrateur.client.soap.CreerRendezVousRequete;
import tn.enicarthage.hopital.orchestrateur.client.soap.FauteRendezVous;
import tn.enicarthage.hopital.orchestrateur.client.soap.ProposerPremierCreneauReponse;
import tn.enicarthage.hopital.orchestrateur.client.soap.ProposerPremierCreneauRequete;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.config.FiltreCorrelationId;
import tn.enicarthage.hopital.orchestrateur.domaine.Creneau;
import tn.enicarthage.hopital.orchestrateur.domaine.FormeRendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.RendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException;

/**
 * Rendez-vous en SOAP (RDV_URL). Les classes JAXB sont générées depuis contracts/soap/rdv.xsd, et chaque
 * message envoyé ou reçu est validé contre ce schéma.
 */
@Component
@Profile("!mock")
public class RendezVousSoapClient implements RendezVousClient {
    static final String SERVICE = "Rendez-vous";

    private final WebServiceTemplate template;
    private final Jaxb2Marshaller marshaller;
    private final DatatypeFactory dates;

    public RendezVousSoapClient(@Value("${orchestrateur.rdv-url}") String url) throws Exception {
        marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath(ProposerPremierCreneauRequete.class.getPackageName());
        marshaller.setSchema(new ClassPathResource("soap/rdv.xsd"));
        marshaller.afterPropertiesSet();

        HttpUrlConnectionMessageSender envoi = new HttpUrlConnectionMessageSender();
        envoi.setConnectionTimeout(AppelsInternes.DELAI);
        envoi.setReadTimeout(AppelsInternes.DELAI);

        template = new WebServiceTemplate(marshaller);
        template.setDefaultUri(url);
        template.setMessageSender(envoi);
        dates = DatatypeFactory.newInstance();
    }

    @Override
    public Optional<Creneau> proposerPremierCreneau(UUID medecinId, int delaiMaxHeures, boolean urgence) {
        ProposerPremierCreneauRequete requete = new ProposerPremierCreneauRequete();
        requete.setMedecinId(medecinId.toString());
        requete.setDelaiMaxHeures(delaiMaxHeures);
        requete.setUrgence(urgence);
        ProposerPremierCreneauReponse reponse = envoyer("ProposerPremierCreneau", true, requete, ProposerPremierCreneauReponse.class);
        return Optional.ofNullable(reponse.getCreneau())
                .map(c -> new Creneau(instant(c.getDebut()), instant(c.getFin()), c.isUrgence()));
    }

    @Override
    public RendezVous creerRendezVous(UUID medecinId, UUID patientId, Instant debut, FormeRendezVous forme, String motif) {
        CreerRendezVousRequete requete = new CreerRendezVousRequete();
        requete.setMedecinId(medecinId.toString());
        requete.setPatientId(patientId.toString());
        requete.setDebut(xml(debut));
        requete.setForme(tn.enicarthage.hopital.orchestrateur.client.soap.FormeRendezVous.valueOf(forme.name()));
        requete.setMotif(motif);
        return domaine(envoyer("CreerRendezVous", false, requete, CreerRendezVousReponse.class).getRendezVous());
    }

    @Override
    public RendezVous deplacerRendezVous(UUID medecinId, UUID rendezVousId, Instant debut) {
        DeplacerRendezVousRequete requete = new DeplacerRendezVousRequete();
        requete.setMedecinId(medecinId.toString());
        requete.setRendezVousId(rendezVousId.toString());
        requete.setDebut(xml(debut));
        return domaine(envoyer("DeplacerRendezVous", false, requete, DeplacerRendezVousReponse.class).getRendezVous());
    }

    @Override
    public RendezVous annulerRendezVous(UUID medecinId, UUID rendezVousId, String motif) {
        AnnulerRendezVousRequete requete = new AnnulerRendezVousRequete();
        requete.setMedecinId(medecinId.toString());
        requete.setRendezVousId(rendezVousId.toString());
        requete.setMotif(motif);
        return domaine(envoyer("AnnulerRendezVous", false, requete, AnnulerRendezVousReponse.class).getRendezVous());
    }

    @Override
    public List<RendezVous> consulterAgenda(UUID medecinId, UUID patientId, Instant debut, Instant fin) {
        ConsulterAgendaRequete requete = new ConsulterAgendaRequete();
        requete.setMedecinId(medecinId == null ? null : medecinId.toString());
        requete.setPatientId(patientId == null ? null : patientId.toString());
        requete.setDebut(xml(debut));
        requete.setFin(xml(fin));
        return envoyer("ConsulterAgenda", true, requete, ConsulterAgendaReponse.class).getRendezVous().stream()
                .map(RendezVousSoapClient::domaine).toList();
    }

    private static RendezVous domaine(tn.enicarthage.hopital.orchestrateur.client.soap.RendezVous r) {
        return new RendezVous(UUID.fromString(r.getId()), UUID.fromString(r.getMedecinId()),
                UUID.fromString(r.getPatientId()), instant(r.getDebut()), instant(r.getFin()),
                FormeRendezVous.valueOf(r.getForme().name()), r.getMotif(), r.isUrgence(), r.getStatut());
    }

    /** {@code lecture} : ProposerPremierCreneau et ConsulterAgenda sont réessayées une fois ; CreerRendezVous jamais. */
    private <T> T envoyer(String operation, boolean lecture, Object requete, Class<T> type) {
        java.util.function.Supplier<T> appel = () -> {
            try {
                return type.cast(template.marshalSendAndReceive(requete, RendezVousSoapClient::ajouterSuivi));
            } catch (SoapFaultClientException faute) {
                throw traduire(faute);
            }
        };
        return lecture
                ? AppelsInternes.lire(SERVICE, operation, appel, RendezVousSoapClient::panne)
                : AppelsInternes.ecrire(SERVICE, operation, appel, RendezVousSoapClient::panne);
    }

    /** Ajoute X-Correlation-Id à la requête HTTP qui porte le message SOAP. */
    private static void ajouterSuivi(WebServiceMessage message) throws IOException {
        TransportContext contexte = TransportContextHolder.getTransportContext();
        if (contexte != null && contexte.getConnection() instanceof HeadersAwareSenderWebServiceConnection connexion) {
            connexion.addRequestHeader(FiltreCorrelationId.EN_TETE, AppelsInternes.correlationId());
        }
    }

    /** Le détail FauteRendezVous donne le code ; SERVICE_INDISPONIBLE : Patients ne répond pas derrière Rendez-vous. */
    private MetierException traduire(SoapFaultClientException faute) {
        SoapFaultDetail detail = faute.getSoapFault().getFaultDetail();
        if (detail != null) {
            Iterator<SoapFaultDetailElement> elements = detail.getDetailEntries();
            while (elements.hasNext()) {
                try {
                    if (marshaller.unmarshal(elements.next().getSource()) instanceof FauteRendezVous f) {
                        if ("SERVICE_INDISPONIBLE".equals(f.getCode())) {
                            return new ServiceIndisponibleException(SERVICE, faute);
                        }
                        return new MetierException(f.getCode(), f.getMessage());
                    }
                } catch (RuntimeException illisible) {
                    // détail hors contrat : code par défaut ci-dessous
                }
            }
        }
        return new MetierException("DONNEES_INVALIDES", faute.getFaultStringOrReason());
    }

    /** Panne à réessayer : réseau, délai dépassé ou erreur HTTP sans faute SOAP. */
    static boolean panne(Throwable e) {
        return e instanceof WebServiceIOException || e instanceof WebServiceTransportException
                || (!(e instanceof MetierException) && AppelsInternes.causeReseau(e));
    }

    private XMLGregorianCalendar xml(Instant instant) {
        return dates.newXMLGregorianCalendar(GregorianCalendar.from(ZonedDateTime.ofInstant(instant, ZoneOffset.UTC)));
    }

    private static Instant instant(XMLGregorianCalendar date) {
        return date.toGregorianCalendar().toInstant();
    }
}
