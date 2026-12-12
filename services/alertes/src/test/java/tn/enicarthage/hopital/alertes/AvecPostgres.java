package tn.enicarthage.hopital.alertes;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Un seul PostgreSQL 16 pour toutes les classes de test : démarré une fois et partagé,
 * car le contexte Spring mis en cache entre les classes garde la même connexion.
 */
abstract class AvecPostgres {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    static {
        POSTGRES.start();
    }
}
