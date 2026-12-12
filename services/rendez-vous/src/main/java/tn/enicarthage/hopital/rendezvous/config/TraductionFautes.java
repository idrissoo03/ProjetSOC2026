package tn.enicarthage.hopital.rendezvous.config;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.server.endpoint.SoapFaultDefinition;
import org.springframework.ws.soap.server.endpoint.SoapFaultMappingExceptionResolver;
import tn.enicarthage.hopital.rendezvous.domaine.FauteMetier;
import tn.enicarthage.hopital.rendezvous.soap.FauteRendezVous;

/** Ajoute le code et le message dans le détail de la faute SOAP. */
@Component
public class TraductionFautes extends SoapFaultMappingExceptionResolver {
    private static final Logger LOG = LoggerFactory.getLogger(TraductionFautes.class);

    public TraductionFautes() {
        var defaut = new SoapFaultDefinition();
        defaut.setFaultCode(SoapFaultDefinition.CLIENT);
        setDefaultFault(defaut);
        setOrder(1);
    }

    @Override
    protected void customizeFault(Object endpoint, Exception ex, SoapFault faute) {
        if (ex instanceof FauteMetier metier) {
            LOG.warn("Faute {} : {}", metier.code, metier.getMessage());
            var detail = new FauteRendezVous();
            detail.setCode(metier.code);
            detail.setMessage(metier.getMessage());
            try {
                JAXBContext.newInstance(FauteRendezVous.class).createMarshaller()
                        .marshal(detail, faute.addFaultDetail().getResult());
            } catch (JAXBException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
