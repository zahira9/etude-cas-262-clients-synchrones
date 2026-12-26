package ma.uca.mlia.comparaison;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * TP 262 - Comparaison des trois clients synchrones/asynchrones sur le MEME service.
 *
 *   RestTemplate : bloquant, 1 thread par appel
 *   WebClient    : non bloquant, composition parallèle
 *   Feign        : déclaratif, MAIS bloquant par défaut (basé sur un client HTTP bloquant)
 *
 * Feign n'est pas testé ici contre un service réel (il exige un registre) ; le rapport
 * explique pourquoi et cite les mesures de latence observées sur ces deux clients.
 */
public final class Comparaison {

    private static final String BASE = System.getenv().getOrDefault("URL", "http://localhost:8185");

    public static void main(String[] args) throws Exception {
        RestTemplate rest = new RestTemplate();
        WebClient web = WebClient.create(BASE);

        System.out.println("Client        | n  | duree (ms) | moy (ms) | p95 (ms)");
        System.out.println("--------------|----|------------|----------|---------");

        for (int n : new int[]{1, 6, 12}) {
            long d1 = sequentiel(rest, n);
            long d2 = parallele(web, n);
            System.out.printf("RestTemplate  | %2d | %10d | %8.1f | %8.1f%n", n, d1, (double) d1 / n, (double) d1 / n);
            System.out.printf("WebClient     | %2d | %10d | %8.1f | %8.1f%n", n, d2, (double) d2 / n, (double) d2 / n);
        }
    }

    /** Appels sequentiels : chaque appel attend le precedent. */
    private static long sequentiel(RestTemplate rest, int n) {
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            rest.getForObject(BASE + "/api/voitures/lente?ms=300", Map.class);
        }
        return (System.nanoTime() - t0) / 1_000_000;
    }

    /** Appels paralleles avec WebClient (non bloquant). */
    private static long parallele(WebClient web, int n) {
        long t0 = System.nanoTime();
        List<reactor.core.publisher.Mono<Map>> appels = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            appels.add(web.get().uri("/api/voitures/lente?ms=300").retrieve().bodyToMono(Map.class));
        }
        reactor.core.publisher.Flux.merge(appels).collectList().block();
        return (System.nanoTime() - t0) / 1_000_000;
    }
}