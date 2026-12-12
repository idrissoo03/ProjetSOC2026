//
// Ce fichier a été généré par Eclipse Implementation of JAXB, v3.0.2 
// Voir https://eclipse-ee4j.github.io/jaxb-ri 
// Toute modification apportée à ce fichier sera perdue lors de la recompilation du schéma source. 
// Généré le : 2026.12.10 à 12:35:58 PM WAT 
//


package tn.enicarthage.hopital.orchestrateur.client.soap;

import jakarta.xml.bind.annotation.XmlEnum;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Classe Java pour FormeRendezVous.
 * 
 * <p>Le fragment de schéma suivant indique le contenu attendu figurant dans cette classe.
 * <pre>
 * &lt;simpleType name="FormeRendezVous"&gt;
 *   &lt;restriction base="{http://www.w3.org/2001/XMLSchema}string"&gt;
 *     &lt;enumeration value="URGENCES"/&gt;
 *     &lt;enumeration value="PRESENTIEL"/&gt;
 *     &lt;enumeration value="TELECONSULTATION"/&gt;
 *   &lt;/restriction&gt;
 * &lt;/simpleType&gt;
 * </pre>
 * 
 */
@XmlType(name = "FormeRendezVous")
@XmlEnum
public enum FormeRendezVous {

    URGENCES,
    PRESENTIEL,
    TELECONSULTATION;

    public String value() {
        return name();
    }

    public static FormeRendezVous fromValue(String v) {
        return valueOf(v);
    }

}
