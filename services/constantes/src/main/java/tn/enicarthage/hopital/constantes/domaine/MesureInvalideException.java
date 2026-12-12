package tn.enicarthage.hopital.constantes.domaine;

import java.util.List;

/** Mesure aux valeurs impossibles ou incomplète (CON-03). */
public class MesureInvalideException extends RuntimeException {

    private final List<String> erreurs;

    public MesureInvalideException(List<String> erreurs) {
        super("Mesure rejetée : " + String.join(" ; ", erreurs) + ".");
        this.erreurs = List.copyOf(erreurs);
    }

    public List<String> erreurs() {
        return erreurs;
    }
}
