package tn.enicarthage.hopital.constantes.domaine;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.enicarthage.hopital.constantes.client.TransmissionMesures;
import tn.enicarthage.hopital.constantes.config.ProprietesConstantes;

/** Règles métier du service Constantes (CON-03 à CON-08). */
@Service
public class ServiceMesures {

    private static final Logger LOG = LoggerFactory.getLogger(ServiceMesures.class);

    private final MesureRepository repository;
    private final TransmissionMesures transmission;
    private final ProprietesConstantes proprietes;
    private final Clock horloge;

    public ServiceMesures(MesureRepository repository, TransmissionMesures transmission,
                          ProprietesConstantes proprietes, Clock horloge) {
        this.repository = repository;
        this.transmission = transmission;
        this.proprietes = proprietes;
        this.horloge = horloge;
    }

    /**
     * Valide (CON-03), enregistre avec l'heure de réception (CON-04), puis transmet
     * à l'orchestrateur sans attendre (CON-05).
     *
     * @throws MesureInvalideException si la mesure est impossible : rien n'est enregistré ni transmis
     */
    public MesureVitale recevoir(String capteurId, Instant horodatage, int frequenceCardiaque, int saturation,
                                 double temperature, int tensionSystolique, int frequenceRespiratoire) {
        ValidateurMesure.valider(capteurId, horodatage, frequenceCardiaque, saturation, temperature,
                tensionSystolique, frequenceRespiratoire);
        MesureVitale mesure = new MesureVitale(UUID.randomUUID(), capteurId,
                horodatage.truncatedTo(ChronoUnit.MICROS), Instant.now(horloge).truncatedTo(ChronoUnit.MICROS),
                frequenceCardiaque, saturation, temperature, tensionSystolique, frequenceRespiratoire);
        repository.enregistrer(mesure);
        LOG.info("Mesure {} du capteur {} enregistrée", mesure.id(), capteurId);
        transmission.transmettre(mesure);
        return mesure;
    }

    /** CON-06. */
    public MesureVitale derniere(String capteurId) {
        exigerCapteur(capteurId);
        return repository.derniere(capteurId).orElseThrow(() -> new CapteurInconnuException(capteurId));
    }

    /** CON-07 : bornes facultatives ; sans début, depuis toujours ; sans fin, jusqu'à maintenant. */
    public void historique(String capteurId, Instant debut, Instant fin, Consumer<MesureVitale> action) {
        exigerCapteur(capteurId);
        Instant de = debut != null ? debut : Instant.EPOCH;
        Instant a = fin != null ? fin : Instant.now(horloge);
        if (a.isBefore(de)) {
            throw new MesureInvalideException(java.util.List.of("fin est antérieure à debut"));
        }
        if (repository.derniereMesureLe(capteurId).isEmpty()) {
            throw new CapteurInconnuException(capteurId);
        }
        repository.parcourirHistorique(capteurId, de, a, action);
    }

    /** CON-08 : silencieux si aucune mesure reçue depuis plus de CAPTEUR_SILENCE_SECONDES. */
    public StatutCapteur statut(String capteurId) {
        exigerCapteur(capteurId);
        Instant derniere = repository.derniereMesureLe(capteurId)
                .orElseThrow(() -> new CapteurInconnuException(capteurId));
        boolean silencieux = derniere.plus(proprietes.delaiSilence()).isBefore(Instant.now(horloge));
        return new StatutCapteur(capteurId, silencieux, derniere);
    }

    private static void exigerCapteur(String capteurId) {
        if (capteurId == null || capteurId.isBlank()) {
            throw new MesureInvalideException(java.util.List.of("capteur_id est obligatoire"));
        }
    }
}
