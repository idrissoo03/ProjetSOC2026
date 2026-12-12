package tn.enicarthage.hopital.simulateur.domaine;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Lit capteurs.yml et profils/*.yml, puis applique CRISE_CAPTEUR. Toute erreur
 * de configuration arrête le simulateur au démarrage avec un message clair.
 */
public final class ChargeurConfiguration {

    public static final String PROFIL_CRISE = "crise";

    private ChargeurConfiguration() {
    }

    public static List<Capteur> charger(Path repertoire, String criseCapteur) {
        Map<String, Profil> profils = chargerProfils(repertoire.resolve("profils"));
        Map<String, String> affectations = chargerAffectations(repertoire.resolve("capteurs.yml"));

        if (criseCapteur != null && !criseCapteur.isBlank()) {
            String id = criseCapteur.trim();
            if (!affectations.containsKey(id)) {
                throw new IllegalStateException("CRISE_CAPTEUR=" + id + " : capteur absent de capteurs.yml "
                        + affectations.keySet() + ".");
            }
            affectations.put(id, PROFIL_CRISE);
        }

        List<Capteur> capteurs = new ArrayList<>();
        affectations.forEach((id, nomProfil) -> {
            Profil profil = profils.get(nomProfil);
            if (profil == null) {
                throw new IllegalStateException("Capteur " + id + " : profil « " + nomProfil + " » introuvable dans "
                        + "profils/ " + profils.keySet() + ".");
            }
            capteurs.add(new Capteur(id, profil));
        });
        return capteurs;
    }

    public static Map<String, Profil> chargerProfils(Path dossier) {
        Map<String, Profil> profils = new LinkedHashMap<>();
        try (var fichiers = Files.list(dossier)) {
            for (Path fichier : fichiers.filter(f -> f.toString().endsWith(".yml")).sorted().toList()) {
                Profil profil = lireProfil(fichier);
                profils.put(profil.nom(), profil);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Dossier des profils illisible : " + dossier.toAbsolutePath() + ".", e);
        }
        if (!profils.containsKey(PROFIL_CRISE)) {
            throw new IllegalStateException("Le profil « crise » est obligatoire dans " + dossier.toAbsolutePath() + ".");
        }
        return profils;
    }

    @SuppressWarnings("unchecked")
    static Map<String, String> chargerAffectations(Path fichier) {
        Map<String, Object> racine = lireYaml(fichier);
        Object capteurs = racine.get("capteurs");
        if (!(capteurs instanceof Map<?, ?> table) || table.isEmpty()) {
            throw new IllegalStateException(fichier + " : la clé « capteurs » doit lister au moins un capteur.");
        }
        Map<String, String> affectations = new LinkedHashMap<>();
        ((Map<Object, Object>) table).forEach((id, profil) -> affectations.put(id.toString(), String.valueOf(profil)));
        return affectations;
    }

    private static Profil lireProfil(Path fichier) {
        Map<String, Object> yaml = lireYaml(fichier);
        try {
            return new Profil(
                    texte(yaml, "nom"),
                    String.valueOf(yaml.getOrDefault("description", "")),
                    plage(yaml, "frequenceCardiaque"),
                    plage(yaml, "saturation"),
                    plage(yaml, "temperature"),
                    plage(yaml, "tensionSystolique"),
                    plage(yaml, "frequenceRespiratoire"),
                    evolution(yaml),
                    secondes(yaml, "silenceApresSecondes"));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Profil " + fichier.getFileName() + " invalide : " + e.getMessage() + ".", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Evolution evolution(Map<String, Object> yaml) {
        if (!(yaml.get("evolution") instanceof Map<?, ?> table)) {
            return null;
        }
        Map<String, Object> e = (Map<String, Object>) table;
        return new Evolution(secondes(e, "apresSecondes"), secondes(e, "dureeSecondes"),
                plage(e, "frequenceCardiaque"), plage(e, "saturation"), plage(e, "temperature"),
                plage(e, "tensionSystolique"), plage(e, "frequenceRespiratoire"));
    }

    /** Durée en secondes, 0 si absente. */
    private static int secondes(Map<String, Object> yaml, String cle) {
        Object valeur = yaml.getOrDefault(cle, 0);
        if (!(valeur instanceof Integer secondes) || secondes < 0) {
            throw new IllegalArgumentException("« " + cle + " » doit être un nombre de secondes positif");
        }
        return secondes;
    }

    private static String texte(Map<String, Object> yaml, String cle) {
        Object valeur = yaml.get(cle);
        if (valeur == null || valeur.toString().isBlank()) {
            throw new IllegalArgumentException("« " + cle + " » est obligatoire");
        }
        return valeur.toString();
    }

    private static Plage plage(Map<String, Object> yaml, String cle) {
        if (!(yaml.get(cle) instanceof Map<?, ?> plage) || !(plage.get("min") instanceof Number min)
                || !(plage.get("max") instanceof Number max)) {
            throw new IllegalArgumentException("« " + cle + " » doit avoir la forme { min: …, max: … }");
        }
        try {
            return new Plage(min.doubleValue(), max.doubleValue());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(cle + " : " + e.getMessage());
        }
    }

    private static Map<String, Object> lireYaml(Path fichier) {
        try (Reader lecteur = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            Map<String, Object> contenu = new Yaml(new SafeConstructor(new LoaderOptions())).load(lecteur);
            if (contenu == null) {
                throw new IllegalStateException(fichier + " est vide.");
            }
            return contenu;
        } catch (IOException e) {
            throw new IllegalStateException("Fichier illisible : " + fichier.toAbsolutePath() + ".", e);
        }
    }
}
