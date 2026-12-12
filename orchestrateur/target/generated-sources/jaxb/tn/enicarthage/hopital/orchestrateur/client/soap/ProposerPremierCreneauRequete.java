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
 *         &lt;element name="medecinId" type="{http://www.w3.org/2001/XMLSchema}string"/&gt;
 *         &lt;element name="delaiMaxHeures" type="{http://www.w3.org/2001/XMLSchema}int"/&gt;
 *         &lt;element name="urgence" type="{http://www.w3.org/2001/XMLSchema}boolean"/&gt;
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
    "medecinId",
    "delaiMaxHeures",
    "urgence"
})
@XmlRootElement(name = "ProposerPremierCreneauRequete")
public class ProposerPremierCreneauRequete {

    @XmlElement(required = true)
    protected String medecinId;
    protected int delaiMaxHeures;
    protected boolean urgence;

    /**
     * Obtient la valeur de la propriété medecinId.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getMedecinId() {
        return medecinId;
    }

    /**
     * Définit la valeur de la propriété medecinId.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setMedecinId(String value) {
        this.medecinId = value;
    }

    /**
     * Obtient la valeur de la propriété delaiMaxHeures.
     * 
     */
    public int getDelaiMaxHeures() {
        return delaiMaxHeures;
    }

    /**
     * Définit la valeur de la propriété delaiMaxHeures.
     * 
     */
    public void setDelaiMaxHeures(int value) {
        this.delaiMaxHeures = value;
    }

    /**
     * Obtient la valeur de la propriété urgence.
     * 
     */
    public boolean isUrgence() {
        return urgence;
    }

    /**
     * Définit la valeur de la propriété urgence.
     * 
     */
    public void setUrgence(boolean value) {
        this.urgence = value;
    }

}
