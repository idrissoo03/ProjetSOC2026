//
// Ce fichier a été généré par Eclipse Implementation of JAXB, v3.0.2 
// Voir https://eclipse-ee4j.github.io/jaxb-ri 
// Toute modification apportée à ce fichier sera perdue lors de la recompilation du schéma source. 
// Généré le : 2026.12.10 à 12:35:58 PM WAT 
//


package tn.enicarthage.hopital.orchestrateur.client.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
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
 *         &lt;element name="rendezVous" type="{http://enicarthage.tn/hopital/rdv/v1}RendezVous"/&gt;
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
    "rendezVous"
})
@XmlRootElement(name = "DeplacerRendezVousReponse")
public class DeplacerRendezVousReponse {

    @XmlElement(required = true)
    protected RendezVous rendezVous;

    /**
     * Obtient la valeur de la propriété rendezVous.
     * 
     * @return
     *     possible object is
     *     {@link RendezVous }
     *     
     */
    public RendezVous getRendezVous() {
        return rendezVous;
    }

    /**
     * Définit la valeur de la propriété rendezVous.
     * 
     * @param value
     *     allowed object is
     *     {@link RendezVous }
     *     
     */
    public void setRendezVous(RendezVous value) {
        this.rendezVous = value;
    }

}
