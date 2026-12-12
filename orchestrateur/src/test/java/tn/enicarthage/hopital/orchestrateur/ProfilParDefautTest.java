package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClient;
import tn.enicarthage.hopital.orchestrateur.client.AlertesGraphQlClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousSoapClient;

/** Sans profil : les vrais clients GraphQL et SOAP ; /actuator/health répond (phase 2 section 11). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProfilParDefautTest {

    @Autowired
    private AlertesClient alertes;

    @Autowired
    private RendezVousClient rendezVous;

    @LocalServerPort
    private int port;

    @Test
    void vraisClientsEtSante() {
        assertThat(alertes).isInstanceOf(AlertesGraphQlClient.class);
        assertThat(rendezVous).isInstanceOf(RendezVousSoapClient.class);
        var sante = RestClient.create("http://localhost:" + port).get().uri("/actuator/health")
                .header("X-Correlation-Id", "corr-sante").retrieve().toEntity(String.class);
        assertThat(sante.getBody()).contains("\"status\":\"UP\"");
        assertThat(sante.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("corr-sante");
    }
}
