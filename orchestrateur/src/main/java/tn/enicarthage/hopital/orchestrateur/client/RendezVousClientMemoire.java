package tn.enicarthage.hopital.orchestrateur.client;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.orchestrateur.domaine.Creneau;
import tn.enicarthage.hopital.orchestrateur.domaine.FormeRendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.RendezVous;

/**
 * Doublure en mémoire de Rendez-vous (profil « mock »). Journalise chaque appel reçu et suit les
 * règles de l'agenda (RDV-07, RDV-08) : créneaux de 20 minutes, 08:00-17:00 heure de Tunis du lundi
 * au vendredi, 16:20 et 16:40 réservés aux urgences, un seul rendez-vous par créneau (CRENEAU_OCCUPE).
 */
@Component
@Profile("mock")
public class RendezVousClientMemoire implements RendezVousClient {
    private static final Logger LOG = LoggerFactory.getLogger(RendezVousClientMemoire.class);
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final Duration DUREE = Duration.ofMinutes(20);
    private static final LocalTime OUVERTURE = LocalTime.of(8, 0);
    private static final LocalTime FERMETURE = LocalTime.of(17, 0);
    private static final LocalTime DEBUT_URGENCES = LocalTime.of(16, 20);

    private final List<RendezVous> agenda = new ArrayList<>();

    @Override
    public synchronized Optional<Creneau> proposerPremierCreneau(UUID medecinId, int delaiMaxHeures, boolean urgence) {
        LOG.info("[mock Rendez-vous] ProposerPremierCreneau reçu : medecinId={}, delaiMaxHeures={}, urgence={}",
                medecinId, delaiMaxHeures, urgence);
        Instant limite = Instant.now().plus(Duration.ofHours(delaiMaxHeures));
        ZonedDateTime t = prochainPas(ZonedDateTime.now(TUNIS));
        while (!t.toInstant().isAfter(limite)) {
            if (ouvert(t) && (urgence || !reserveUrgence(t)) && libre(medecinId, t.toInstant())) {
                return Optional.of(new Creneau(t.toInstant(), t.toInstant().plus(DUREE), reserveUrgence(t)));
            }
            t = t.plus(DUREE);
        }
        return Optional.empty();
    }

    @Override
    public synchronized RendezVous creerRendezVous(UUID medecinId, UUID patientId, Instant debut,
                                                   FormeRendezVous forme, String motif) {
        LOG.info("[mock Rendez-vous] CreerRendezVous reçu : medecinId={}, patientId={}, debut={}, forme={}, motif={}",
                medecinId, patientId, debut, forme, motif);
        ZonedDateTime t = debut.atZone(TUNIS);
        if (!ouvert(t) || t.getMinute() % 20 != 0 || t.getSecond() != 0 || t.getNano() != 0) {
            throw new MetierException("DONNEES_INVALIDES", "Ce début ne correspond à aucun créneau de l'agenda.");
        }
        if (!libre(medecinId, debut)) {
            throw new MetierException("CRENEAU_OCCUPE", "Ce créneau vient d'être pris.");
        }
        RendezVous rdv = new RendezVous(UUID.randomUUID(), medecinId, patientId, debut, debut.plus(DUREE), forme,
                motif, reserveUrgence(t), "PLANIFIE");
        agenda.add(rdv);
        return rdv;
    }

    @Override
    public synchronized RendezVous deplacerRendezVous(UUID medecinId, UUID rendezVousId, Instant debut) {
        RendezVous ancien = planifie(medecinId, rendezVousId);
        if (!libre(medecinId, debut)) {
            throw new MetierException("CRENEAU_OCCUPE", "Ce créneau vient d'être pris.");
        }
        return remplacer(ancien, new RendezVous(ancien.id(), medecinId, ancien.patientId(), debut, debut.plus(DUREE),
                ancien.forme(), ancien.motif(), reserveUrgence(debut.atZone(TUNIS)), "PLANIFIE"));
    }

    @Override
    public synchronized RendezVous annulerRendezVous(UUID medecinId, UUID rendezVousId, String motif) {
        RendezVous r = planifie(medecinId, rendezVousId);
        return remplacer(r, new RendezVous(r.id(), medecinId, r.patientId(), r.debut(), r.fin(), r.forme(), r.motif(),
                r.urgence(), "ANNULE"));
    }

    private RendezVous planifie(UUID medecinId, UUID rendezVousId) {
        return agenda.stream().filter(r -> r.id().equals(rendezVousId) && r.medecinId().equals(medecinId)
                        && "PLANIFIE".equals(r.statut())).findFirst()
                .orElseThrow(() -> new MetierException("RENDEZ_VOUS_INEXISTANT", "Ce rendez-vous n'existe pas dans votre agenda."));
    }

    private RendezVous remplacer(RendezVous ancien, RendezVous nouveau) {
        agenda.remove(ancien);
        agenda.add(nouveau);
        return nouveau;
    }

    @Override
    public synchronized List<RendezVous> consulterAgenda(UUID medecinId, UUID patientId, Instant debut, Instant fin) {
        LOG.info("[mock Rendez-vous] ConsulterAgenda reçu : medecinId={}, patientId={}, debut={}, fin={}",
                medecinId, patientId, debut, fin);
        if (medecinId == null && patientId == null) {
            throw new MetierException("DONNEES_INVALIDES", "Indiquez un médecin ou un patient.");
        }
        if (!fin.isAfter(debut)) {
            throw new MetierException("DONNEES_INVALIDES", "La fin de la période doit être après son début.");
        }
        return agenda.stream()
                .filter(r -> medecinId == null || r.medecinId().equals(medecinId))
                .filter(r -> patientId == null || r.patientId().equals(patientId))
                .filter(r -> !r.debut().isBefore(debut) && r.debut().isBefore(fin))
                .sorted(java.util.Comparator.comparing(RendezVous::debut))
                .toList();
    }

    private boolean libre(UUID medecinId, Instant debut) {
        return agenda.stream().noneMatch(r -> r.medecinId().equals(medecinId) && r.debut().equals(debut));
    }

    private static boolean ouvert(ZonedDateTime t) {
        LocalTime heure = t.toLocalTime();
        return t.getDayOfWeek() != DayOfWeek.SATURDAY && t.getDayOfWeek() != DayOfWeek.SUNDAY
                && !heure.isBefore(OUVERTURE) && heure.plus(DUREE).compareTo(FERMETURE) <= 0;
    }

    private static boolean reserveUrgence(ZonedDateTime t) {
        return !t.toLocalTime().isBefore(DEBUT_URGENCES);
    }

    /** Premier début de créneau (minute 0, 20 ou 40) après {@code t}. */
    private static ZonedDateTime prochainPas(ZonedDateTime t) {
        ZonedDateTime heure = t.truncatedTo(ChronoUnit.HOURS);
        while (!heure.isAfter(t)) {
            heure = heure.plus(DUREE);
        }
        return heure;
    }
}
