package tn.enicarthage.hopital.constantes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.Timestamp;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.stub.MetadataUtils;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.enicarthage.hopital.constantes.client.ClientOrchestrateur;
import tn.enicarthage.hopital.constantes.config.IntercepteurCorrelationId;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.Mesure;

/** Phase 2 section 11 : x-correlation-id reçu figure dans chaque ligne de journal, y compris un rejet. */
@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class JournalCorrelationTest {

    @MockitoBean
    private ClientOrchestrateur orchestrateur;

    @Test
    void leRejetDUneMesureEstJournaliseAvecLIdentifiantRecu(CapturedOutput sortie) {
        Metadata entetes = new Metadata();
        entetes.put(IntercepteurCorrelationId.CLE, "corr-rejet-42");
        ManagedChannel canal = InProcessChannelBuilder.forName("constantes-test").directExecutor().build();
        try {
            var stub = ConstantesGrpc.newBlockingStub(canal)
                    .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(entetes));
            Mesure mesure = Mesure.newBuilder().setCapteurId("CAP-JOURNAL")
                    .setHorodatage(Timestamp.newBuilder().setSeconds(Instant.now().getEpochSecond()))
                    .setFrequenceCardiaque(72).setSaturation(120).setTemperature(37.0)
                    .setTensionSystolique(120).setFrequenceRespiratoire(16).build();

            assertThatThrownBy(() -> stub.envoyerMesure(mesure)).isInstanceOf(StatusRuntimeException.class);
        } finally {
            canal.shutdownNow();
        }

        assertThat(sortie.getOut().lines()
                .filter(ligne -> ligne.contains("saturation 120 %"))
                .toList())
                .isNotEmpty()
                .allMatch(ligne -> ligne.contains("\"correlationId\":\"corr-rejet-42\""));
    }
}
