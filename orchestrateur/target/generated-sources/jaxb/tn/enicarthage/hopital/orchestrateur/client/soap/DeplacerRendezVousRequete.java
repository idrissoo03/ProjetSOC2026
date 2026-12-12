//
// Ce fichier a été généré par Eclipse Implementation of JAXB, v3.0.2 
// Voir https://eclipse-ee4j.github.io/jaxb-ri 
// Toute modification apportée à ce fichier sera perdue lors de la recompilation du schéma source. 
// Généré le : 2026.12.10 à 12:35:58 PM WAT 
//


package tn.enicarthage.hopital.orchestrateur.client.soap;

import javax.xml.datatype.XMLGregorianCalendar;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlSchemaType;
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
 *         &lt;element name="rendezVousId" type="{http://www.w3.org/2001/XMLSchema}string"/&gt;
 *         &lt;element name="debut" type="{http://www.w3.org/2001/XMLSchema}dateTime"/&gt;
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
    "rendezVousId",
    "debut"
})
@XmlRootElement(name = "DeplacerRendezVousRequete")
public class DeplacerRendezVousRequete {

    @XmlElement(required = true)
    protected String medecinId;
    @XmlElement(required = true)
    protected String rendezVousId;
    @XmlElement(required = true)
    @XmlSchemaType(name = "dateTime")
    protected XMLGregorianCalendar debut;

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
     * Obtient la valeur de la propriété rendezVousId.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getRendezVousId() {
        return rendezVousId;
    }

    /**
     * Définit la valeur de la propriété rendezVousId.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setRendezVousId(String value) {
        this.rendezVousId = value;
    }

    /**
     * Obtient la valeur de la propriété debut.
     * 
     * @return
     *     possible object is
     *     {@link XMLGregorianCalendar }
     *     
     */
    public XMLGregorianCalendar getDebut() {
        return debut;
    }

    /**
     * Définit la valeur de la propriété debut.
     * 
     * @param value
     *     allowed object is
     *     {@link XMLGregorianCalendar }
     *     
     */
    public void setDebut(XMLGregorianCalendar value) {
        this.debut = value;
    }

}
