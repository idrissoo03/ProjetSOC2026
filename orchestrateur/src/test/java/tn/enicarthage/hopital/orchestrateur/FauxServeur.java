package tn.enicarthage.hopital.orchestrateur;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/** Faux service HTTP pour les tests : enregistre chaque requête reçue et répond selon {@code reponse}. */
final class FauxServeur implements AutoCloseable {

    record Requete(String methode, String chemin, String correlationId, String corps) {}

    record Reponse(int statut, String typeContenu, String corps, long attenteMillis) {
        static Reponse json(int statut, String corps) {
            return new Reponse(statut, "application/json", corps, 0);
        }

        static Reponse xml(int statut, String corps) {
            return new Reponse(statut, "text/xml; charset=utf-8", corps, 0);
        }

        static Reponse lente(long attenteMillis) {
            return new Reponse(200, "application/json", "{}", attenteMillis);
        }
    }

    final List<Requete> recues = new CopyOnWriteArrayList<>();
    volatile Function<Requete, Reponse> reponse = r -> Reponse.json(200, "{}");
    private final HttpServer serveur;

    FauxServeur() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        serveur.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        serveur.createContext("/", this::traiter);
        serveur.start();
    }

    String url() {
        return "http://127.0.0.1:" + serveur.getAddress().getPort();
    }

    private void traiter(HttpExchange echange) throws IOException {
        Requete requete = new Requete(echange.getRequestMethod(), echange.getRequestURI().getRawPath(),
                echange.getRequestHeaders().getFirst("X-Correlation-Id"),
                new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        recues.add(requete);
        Reponse r;
        try {
            r = reponse.apply(requete);
        } catch (RuntimeException e) {
            e.printStackTrace();
            r = Reponse.json(500, "{\"erreurDuFauxServeur\":\"" + e.getClass().getSimpleName() + "\"}");
        }
        try {
            if (r.attenteMillis() > 0) {
                Thread.sleep(r.attenteMillis());
            }
            byte[] octets = r.corps().getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", r.typeContenu());
            echange.sendResponseHeaders(r.statut(), octets.length == 0 ? -1 : octets.length);
            if (octets.length > 0) {
                echange.getResponseBody().write(octets);
            }
        } catch (InterruptedException | IOException e) {
            // le client a abandonné (délai dépassé)
        } finally {
            echange.close();
        }
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
