package tn.enicarthage.hopital.constantes.api;

import com.google.protobuf.Timestamp;
import java.time.Instant;
import tn.enicarthage.hopital.constantes.domaine.MesureVitale;
import tn.enicarthage.hopital.constantes.grpc.Mesure;

/** Conversions entre messages Protobuf et objets du domaine. */
final class ConversionGrpc {

    private ConversionGrpc() {
    }

    static Instant instant(boolean present, Timestamp t) {
        return present ? Instant.ofEpochSecond(t.getSeconds(), t.getNanos()) : null;
    }

    static Timestamp timestamp(Instant i) {
        return Timestamp.newBuilder().setSeconds(i.getEpochSecond()).setNanos(i.getNano()).build();
    }

    static Mesure versGrpc(MesureVitale m) {
        return Mesure.newBuilder()
                .setCapteurId(m.capteurId())
                .setHorodatage(timestamp(m.horodatageEmission()))
                .setFrequenceCardiaque(m.frequenceCardiaque())
                .setSaturation(m.saturation())
                .setTemperature(m.temperature())
                .setTensionSystolique(m.tensionSystolique())
                .setFrequenceRespiratoire(m.frequenceRespiratoire())
                .build();
    }
}
