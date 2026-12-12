package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tn.enicarthage.hopital.patients.domaine.ServiceMedecins;

@RestController
@Tag(name = "Medecins")
public class MedecinController {

    private final ServiceMedecins medecins;

    public MedecinController(ServiceMedecins medecins) {
        this.medecins = medecins;
    }

    @PostMapping("/medecins/connexion")
    @ApiResponse(responseCode = "200", description = "Identifiants corrects", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Champ manquant ou valeur impossible (DONNEES_INVALIDES)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "401", description = "Identifiants incorrects (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "connecter", summary = "Vérifier le login et le mot de passe d'un médecin (PAT-08, PAT-11)")
    public MedecinConnecte connecter(@Valid @RequestBody Connexion connexion) {
        return MedecinConnecte.de(medecins.connecter(connexion.login(), connexion.motDePasse()));
    }

    @org.springframework.web.bind.annotation.GetMapping("/medecins/{id}")
    @ApiResponse(responseCode = "200", description = "Le médecin", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Médecin inconnu (MEDECIN_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "lireMedecin", summary = "Profil d'un médecin, avec son téléphone et son rôle (PAT-11)")
    public ProfilMedecin lire(@org.springframework.web.bind.annotation.PathVariable java.util.UUID id) {
        var m = medecins.parId(id);
        return new ProfilMedecin(m.id(), m.nom(), m.prenom(), m.telephone(), m.role());
    }
}
