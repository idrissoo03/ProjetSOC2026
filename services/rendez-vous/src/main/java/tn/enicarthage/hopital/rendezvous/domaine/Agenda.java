package tn.enicarthage.hopital.rendezvous.domaine;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** Règles de l'agenda (RDV-07, RDV-08). */
@Service
public class Agenda {
    private final RendezVousRepository rendezVous;
    private final ZoneId zone;
    private final LocalTime ouverture;
    private final LocalTime fermeture;
    private final LocalTime debutUrgences;
    private final int duree;

    public Agenda(RendezVousRepository rendezVous,
                  @Value("${rdv.zone}") String zone,
                  @Value("${rdv.ouverture}") String ouverture,
                  @Value("${rdv.fermeture}") String fermeture,
                  @Value("${rdv.debut-urgences}") String debutUrgences,
                  @Value("${rdv.duree-minutes}") int duree) {
        this.rendezVous = rendezVous;
        this.zone = ZoneId.of(zone);
        this.ouverture = LocalTime.parse(ouverture);
        this.fermeture = LocalTime.parse(fermeture);
        this.debutUrgences = LocalTime.parse(debutUrgences);
        this.duree = duree;
    }

    public record Creneau(OffsetDateTime debut, OffsetDateTime fin, boolean urgence) {}

    /** RDV-02 : premier créneau libre dans le délai. */
    public Optional<Creneau> premierLibre(UUID medecinId, int delaiMaxHeures, boolean urgence) {
        if (delaiMaxHeures <= 0 || delaiMaxHeures > 24 * 90) {
            throw new FauteMetier("DONNEES_INVALIDES", "Le délai doit être compris entre 1 et 2160 heures.");
        }
        Set<Instant> pris = rendezVous.findByMedecinIdAndStatut(medecinId, "PLANIFIE").stream()
                .map(r -> r.debut.toInstant())
                .collect(Collectors.toSet());
        ZonedDateTime maintenant = ZonedDateTime.now(zone);
        ZonedDateTime limite = maintenant.plusHours(delaiMaxHeures);
        for (LocalDate jour = maintenant.toLocalDate(); !jour.isAfter(limite.toLocalDate()); jour = jour.plusDays(1)) {
            for (LocalTime h = ouverture; h.isBefore(fermeture); h = h.plusMinutes(duree)) {
                ZonedDateTime debut = ZonedDateTime.of(jour, h, zone);
                boolean reserveUrgence = !h.isBefore(debutUrgences);
                if (ouvre(jour) && debut.isAfter(maintenant) && !debut.isAfter(limite)
                        && (urgence || !reserveUrgence) && !pris.contains(debut.toInstant())) {
                    return Optional.of(new Creneau(utc(debut), utc(debut.plusMinutes(duree)), reserveUrgence));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * RDV-06 : agenda d'un médecin ou rendez-vous d'un patient (au moins l'un des deux), début dans
     * [debut, fin), tous statuts, triés par début.
     */
    public List<RendezVousEntite> consulter(UUID medecinId, UUID patientId, Instant debut, Instant fin) {
        if (medecinId == null && patientId == null) {
            throw new FauteMetier("DONNEES_INVALIDES", "Indiquez un médecin ou un patient.");
        }
        if (debut == null || fin == null || !fin.isAfter(debut)) {
            throw new FauteMetier("DONNEES_INVALIDES", "La fin de la période doit être après son début.");
        }
        OffsetDateTime de = debut.atOffset(ZoneOffset.UTC);
        OffsetDateTime a = fin.atOffset(ZoneOffset.UTC);
        if (medecinId != null && patientId != null) {
            return rendezVous.findByMedecinIdAndPatientIdAndDebutGreaterThanEqualAndDebutLessThanOrderByDebut(
                    medecinId, patientId, de, a);
        }
        return medecinId != null
                ? rendezVous.findByMedecinIdAndDebutGreaterThanEqualAndDebutLessThanOrderByDebut(medecinId, de, a)
                : rendezVous.findByPatientIdAndDebutGreaterThanEqualAndDebutLessThanOrderByDebut(patientId, de, a);
    }

    /** RDV-03 : l'index unique empêche la double réservation. */
    public RendezVousEntite creer(UUID medecinId, UUID patientId, Instant debut, String forme, String motif) {
        ZonedDateTime local = creneauValide(debut);
        RendezVousEntite r = new RendezVousEntite();
        r.id = UUID.randomUUID();
        r.medecinId = medecinId;
        r.patientId = patientId;
        r.forme = forme;
        r.motif = motif;
        r.statut = "PLANIFIE";
        r.creeLe = OffsetDateTime.now(ZoneOffset.UTC);
        return placer(r, local);
    }

    /** RDV-04 : déplace un rendez-vous à venir vers un créneau libre. */
    public RendezVousEntite deplacer(UUID medecinId, UUID rendezVousId, Instant debut) {
        RendezVousEntite r = modifiable(medecinId, rendezVousId);
        return placer(r, creneauValide(debut));
    }

    /** RDV-05 : annule un rendez-vous à venir ; rien n'est supprimé, le créneau redevient libre. */
    public RendezVousEntite annuler(UUID medecinId, UUID rendezVousId, String motif) {
        if (motif == null || motif.isBlank()) {
            throw new FauteMetier("DONNEES_INVALIDES", "Indiquez le motif de l'annulation.");
        }
        RendezVousEntite r = modifiable(medecinId, rendezVousId);
        r.statut = "ANNULE";
        r.motifAnnulation = motif.strip();
        r.annuleLe = OffsetDateTime.now(ZoneOffset.UTC);
        return rendezVous.saveAndFlush(r);
    }

    private RendezVousEntite modifiable(UUID medecinId, UUID rendezVousId) {
        RendezVousEntite r = rendezVous.findById(rendezVousId)
                .filter(x -> x.medecinId.equals(medecinId))
                .orElseThrow(() -> new FauteMetier("RENDEZ_VOUS_INEXISTANT", "Ce rendez-vous n'existe pas dans votre agenda."));
        if (!"PLANIFIE".equals(r.statut) || !r.debut.toInstant().isAfter(Instant.now())) {
            throw new FauteMetier("DONNEES_INVALIDES", "Seul un rendez-vous planifié à venir peut être modifié.");
        }
        return r;
    }

    private ZonedDateTime creneauValide(Instant debut) {
        ZonedDateTime local = debut.atZone(zone);
        LocalTime h = local.toLocalTime();
        boolean aligne = !h.isBefore(ouverture) && h.isBefore(fermeture) && h.getSecond() == 0 && h.getNano() == 0
                && Duration.between(ouverture, h).toMinutes() % duree == 0;
        if (!ouvre(local.toLocalDate()) || !aligne || !debut.isAfter(Instant.now())) {
            throw new FauteMetier("DONNEES_INVALIDES", "Ce créneau n'existe pas dans l'agenda ou est passé.");
        }
        return local;
    }

    /** RDV-07 : l'index unique refuse un créneau déjà pris. */
    private RendezVousEntite placer(RendezVousEntite r, ZonedDateTime local) {
        r.debut = utc(local);
        r.fin = utc(local.plusMinutes(duree));
        r.urgence = !local.toLocalTime().isBefore(debutUrgences);
        try {
            return rendezVous.saveAndFlush(r);
        } catch (DataIntegrityViolationException e) {
            throw new FauteMetier("CRENEAU_OCCUPE", "Ce créneau vient d'être pris.");
        }
    }

    private boolean ouvre(LocalDate jour) {
        return jour.getDayOfWeek() != DayOfWeek.SATURDAY && jour.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    private static OffsetDateTime utc(ZonedDateTime date) {
        return date.toOffsetDateTime().withOffsetSameInstant(ZoneOffset.UTC);
    }
}
