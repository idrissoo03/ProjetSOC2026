package tn.enicarthage.hopital.orchestrateur.domaine;


/** Points d'une constante, renvoyés par le moteur et transmis à Alertes. */
public record PointsConstante(String constante, double valeur, int points) {}
