package tn.enicarthage.hopital.orchestrateur.config;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import org.springframework.boot.json.JsonWriter;
import org.springframework.boot.logging.structured.StructuredLogFormatter;

/**
 * Une ligne JSON par événement : timestamp, niveau, service, correlationId,
 * message (phase 2 section 11).
 */
public class JournalJsonFormatter implements StructuredLogFormatter<ILoggingEvent> {

    private static final String SERVICE = "orchestrateur";

    private final JsonWriter<ILoggingEvent> writer = JsonWriter.<ILoggingEvent>of(membres -> {
        membres.add("timestamp", evenement -> evenement.getInstant().toString());
        membres.add("niveau", evenement -> evenement.getLevel().toString());
        membres.add("service", SERVICE);
        membres.add("correlationId", evenement -> evenement.getMDCPropertyMap().get(FiltreCorrelationId.CLE_MDC));
        membres.add("message", ILoggingEvent::getFormattedMessage);
        membres.add("exception", ILoggingEvent::getThrowableProxy).whenNotNull().as(ThrowableProxyUtil::asString);
    }).withNewLineAtEnd();

    @Override
    public String format(ILoggingEvent evenement) {
        return writer.writeToString(evenement);
    }
}
