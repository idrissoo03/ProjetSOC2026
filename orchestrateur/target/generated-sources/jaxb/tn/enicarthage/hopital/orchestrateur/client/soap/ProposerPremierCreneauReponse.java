//
// Ce fichier a été généré par Eclipse Implementation of JAXB, v3.0.2 
// Voir https://eclipse-ee4j.github.io/jaxb-ri 
// Toute modification apportée à ce fichier sera perdue lors de la recompilation du schéma source. 
// Généré le : 2026.12.10 à 12:35:58 PM WAT 
//


package tn.enicarthage.hopital.orchestrateur.client.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;


/**
 * <p>Classe Java pour anonymous complex type.
 * 
 * <p>Le fragment de schéma suivant indique le contenu attendu figurant dans cette classe.
 * 
 * <pre>
 * &lt;complexType&gt;
 *   &lt;complexContent&gt;
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType"&gt;
 *       &lt;sequence&gt;
 *         &lt;element name="creneau" type="{http://enicarthage.tn/hopital/rdv/v1}Creneau" minOccurs="0"/&gt;
 *       &lt;/sequence&gt;
 *     &lt;/restriction&gt;
 *   &lt;/complexContent&gt;
 * &lt;/complexType&gt;
 * </pre>
 * 
 * 
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "", propOrder = {
    "creneau"
})
@XmlRootElement(name = "ProposerPremierCreneauReponse")
public class ProposerPremierCreneauReponse {

    protected Creneau creneau;

    /**
     * Obtient la valeur de la propriété creneau.
     * 
     * @return
     *     possible object is
     *     {@link Creneau }
     *     
     */
    public Creneau getCreneau() {
        return creneau;
    }

    /**
     * Définit la valeur de la propriété creneau.
     * 
     * @param value
     *     allowed object is
     *     {@link Creneau }
     *     
     */
    public void setCreneau(Creneau value) {
        this.creneau = value;
    }

}
