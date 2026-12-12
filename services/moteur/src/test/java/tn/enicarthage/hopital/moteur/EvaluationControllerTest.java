package tn.enicarthage.hopital.moteur;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class EvaluationControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void evaluationCritique() throws Exception {
        mvc.perform(post("/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", "test-123")
                        .content("""
                                {"capteurId":"CAP-001","horodatage":"2026-11-29T10:15:00Z",
                                 "mesure":{"frequenceCardiaque":118,"saturation":93,"temperature":38.6,
                                           "tensionSystolique":98,"frequenceRespiratoire":22},
                                 "scoresPrecedents":[6,7]}"""))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "test-123"))
                .andExpect(jsonPath("$.scoreTotal").value(9))
                .andExpect(jsonPath("$.niveau").value("CRITIQUE"))
                .andExpect(jsonPath("$.aggravation").value(true))
                .andExpect(jsonPath("$.details.length()").value(5))
                .andExpect(jsonPath("$.details[1].constante").value("saturation"))
                .andExpect(jsonPath("$.details[1].points").value(2))
                .andExpect(jsonPath("$.recommandation.forme").value("URGENCES"))
                .andExpect(jsonPath("$.recommandation.delaiMaxHeures").value(0));
    }

    @Test
    void stableRenvoieRecommandationNull() throws Exception {
        mvc.perform(post("/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mesure":{"frequenceCardiaque":70,"saturation":98,"temperature":37.0,
                                           "tensionSystolique":120,"frequenceRespiratoire":16}}"""))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(jsonPath("$.niveau").value("STABLE"))
                .andExpect(jsonPath("$.recommandation").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void champManquantDonneUneErreur400AuFormatCommun() throws Exception {
        mvc.perform(post("/evaluations").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", "test-400")
                        .content("""
                                {"mesure":{"frequenceCardiaque":70,"temperature":37.0,
                                           "tensionSystolique":120,"frequenceRespiratoire":16}}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"))
                .andExpect(jsonPath("$.message").value("Champ manquant ou valeur impossible."))
                .andExpect(jsonPath("$.details").value(hasItem("mesure.saturation est obligatoire")))
                .andExpect(jsonPath("$.correlationId").value("test-400"))
                .andExpect(jsonPath("$.horodatage", notNullValue()));
    }

    @Test
    void corpsIllisibleDonneUneErreur400() throws Exception {
        mvc.perform(post("/evaluations").contentType(MediaType.APPLICATION_JSON).content("{pas du json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"));
    }

    @Test
    void configurationExposeSeuilsEtRecommandations() throws Exception {
        mvc.perform(get("/configuration"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seuils.frequenceCardiaque[0].max").value(40))
                .andExpect(jsonPath("$.recommandations.A_SURVEILLER.forme").value("TELECONSULTATION"));
    }

    @Test
    void sante() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
