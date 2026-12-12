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
 *         &lt;element name="patientId" type="{http://www.w3.org/2001/XMLSchema}string"/&gt;
 *         &lt;element name="debut" type="{http://www.w3.org/2001/XMLSchema}dateTime"/&gt;
 *         &lt;element name="forme" type="{http://enicarthage.tn/hopital/rdv/v1}FormeRendezVous"/&gt;
 *         &lt;element name="motif" type="{http://www.w3.org/2001/XMLSchema}string"/&gt;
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
    "patientId",
    "debut",
    "forme",
    "motif"
})
@XmlRootElement(name = "CreerRendezVousRequete")
public class CreerRendezVousRequete {

    @XmlElement(required = true)
    protected String medecinId;
    @XmlElement(required = true)
    protected String patientId;
    @XmlElement(required = true)
    @XmlSchemaType(name = "dateTime")
    protected XMLGregorianCalendar debut;
    @XmlElement(required = true)
    @XmlSchemaType(name = "string")
    protected FormeRendezVous forme;
    @XmlElement(required = true)
    protected String motif;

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
     * Obtient la valeur de la propriété patientId.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getPatientId() {
        return patientId;
    }

    /**
     * Définit la valeur de la propriété patientId.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setPatientId(String value) {
        this.patientId = value;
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

    /**
     * Obtient la valeur de la propriété forme.
     * 
     * @return
     *     possible object is
     *     {@link FormeRendezVous }
     *     
     */
    public FormeRendezVous getForme() {
        return forme;
    }

    /**
     * Définit la valeur de la propriété forme.
     * 
     * @param value
     *     allowed object is
     *     {@link FormeRendezVous }
     *     
     */
    public void setForme(FormeRendezVous value) {
        this.forme = value;
    }

    /**
     * Obtient la valeur de la propriété motif.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getMotif() {
        return motif;
    }

    /**
     * Définit la valeur de la propriété motif.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setMotif(String value) {
        this.motif = value;
    }

}
