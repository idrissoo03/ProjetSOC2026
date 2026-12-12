package tn.enicarthage.hopital.constantes.domaine;

/** Capteur qui n'a jamais envoyé de mesure (NOT_FOUND). */
public class CapteurInconnuException extends RuntimeException {

    public CapteurInconnuException(String capteurId) {
        super("Aucune mesure reçue pour le capteur " + capteurId + ".");
    }
}
