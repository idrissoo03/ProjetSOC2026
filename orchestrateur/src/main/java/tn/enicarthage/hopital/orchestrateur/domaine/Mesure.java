package tn.enicarthage.hopital.orchestrateur.domaine;


/** Les cinq constantes d'une mesure (moteur, schéma Mesure). */
public record Mesure(int frequenceCardiaque, int saturation, double temperature, int tensionSystolique, int frequenceRespiratoire) {}
