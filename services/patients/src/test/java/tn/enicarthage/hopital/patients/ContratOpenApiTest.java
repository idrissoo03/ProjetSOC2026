package tn.enicarthage.hopital.patients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;

/**
 * Vérifie que l'API générée par springdoc respecte le contrat écrit
 * contracts/openapi/patients.yaml (contrat d'abord). La spécification générée
 * est écrite dans target/openapi-genere.json pour comparaison.
 */
@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@AutoConfigureMockMvc
class ContratOpenApiTest {

    private static final Path CONTRAT = Path.of("../../contracts/openapi/patients.yaml");

    @Autowired
    private MockMvc mvc;

    private final ObjectMapper json = new ObjectMapper();
    private JsonNode contrat;
    private JsonNode genere;

    @BeforeEach
    void charger() throws Exception {
        try (InputStream entree = Files.newInputStream(CONTRAT)) {
            Map<String, Object> yaml = new Yaml().load(entree);
            contrat = json.valueToTree(yaml);
        }
        String texte = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        Files.writeString(Path.of("target/openapi-genere.json"),
                json.writerWithDefaultPrettyPrinter().writeValueAsString(json.readTree(texte)));
        genere = json.readTree(texte);
    }

    @Test
    void memesCheminsEtMethodes() {
        assertThat(operations(genere)).isEqualTo(operations(contrat));
    }

    @Test
    void memesProprietesEtChampsObligatoiresPourChaqueObjet() {
        JsonNode schemasContrat = contrat.at("/components/schemas");
        JsonNode schemasGeneres = genere.at("/components/schemas");
        schemasContrat.fields().forEachRemaining(entree -> {
            String nom = entree.getKey();
            JsonNode attendu = entree.getValue();
            if (!attendu.has("properties")) {
                return; // énumérations : intégrées en ligne par springdoc
            }
            JsonNode obtenu = schemasGeneres.get(nom);
            assertThat(obtenu).as("schéma %s absent de l'API générée", nom).isNotNull();
            assertThat(noms(obtenu.get("properties"))).as("propriétés de %s", nom)
                    .isEqualTo(noms(attendu.get("properties")));
            assertThat(valeurs(obtenu.get("required"))).as("champs obligatoires de %s", nom)
                    .isEqualTo(valeurs(attendu.get("required")));
        });
    }

    private static Set<String> operations(JsonNode spec) {
        Set<String> operations = new TreeSet<>();
        spec.get("paths").fields().forEachRemaining(chemin ->
                chemin.getValue().fieldNames().forEachRemaining(methode -> {
                    if (!methode.equals("parameters")) {
                        operations.add(methode.toUpperCase() + " " + chemin.getKey());
                    }
                }));
        return operations;
    }

    private static Set<String> noms(JsonNode objet) {
        Set<String> noms = new TreeSet<>();
        if (objet != null) {
            objet.fieldNames().forEachRemaining(noms::add);
        }
        return noms;
    }

    private static Set<String> valeurs(JsonNode tableau) {
        Set<String> valeurs = new TreeSet<>();
        if (tableau != null) {
            tableau.forEach(v -> valeurs.add(v.asText()));
        }
        return valeurs;
    }
}
