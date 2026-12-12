package tn.enicarthage.hopital.constantes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tn.enicarthage.hopital.constantes.client.TransmissionMesures;
import tn.enicarthage.hopital.constantes.config.ProprietesConstantes;
import tn.enicarthage.hopital.constantes.domaine.MesureRepository;
import tn.enicarthage.hopital.constantes.domaine.ServiceMesures;

/** CON-08 : silencieux après plus de 60 secondes sans mesure. */
class SilenceCapteurTest {

    private static final Instant DERNIERE = Instant.parse("2026-11-29T10:00:00Z");

    @Test
    void actifA60SecondesSilencieuxA61() {
        assertThat(statutA(DERNIERE.plusSeconds(60))).isFalse();
        assertThat(statutA(DERNIERE.plusSeconds(61))).isTrue();
    }

    private static boolean statutA(Instant maintenant) {
        MesureRepository repository = mock(MesureRepository.class);
        when(repository.derniereMesureLe("CAP-1")).thenReturn(Optional.of(DERNIERE));
        ServiceMesures service = new ServiceMesures(repository, mock(TransmissionMesures.class),
                new ProprietesConstantes("http://inutile", 60), Clock.fixed(maintenant, ZoneOffset.UTC));
        return service.statut("CAP-1").silencieux();
    }
}
