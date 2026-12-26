# Étude de cas — Clients synchrones : RestTemplate vs Feign vs WebClient (lab 262)

**Cours :** Architecture Microservices — communication entre services

**Question :** le choix d'un client HTTP change-t-il vraiment les performances, et à
partir de quel volume d'appels ? Mesures sur le **même service**, avec une latence servie
contrôlée de **300 ms**.

> Le lab (262) est protégé par connexion ; ce document s'appuie sur son intitulé :
> **« Étude de cas : Clients Synchrones (RestTemplate vs Feign vs WebClient) avec
> Eureka et Consul »**. Les résultats s'appuient sur les TP 19, 20, 21, 23 et 25.

---

## Capture d'exécution

![Comparaison des clients](screenshots/clients-comparaison.png)

Programme : [`comparaison/src/main/java/.../Comparaison.java`](comparaison/src/main/java/ma/uca/mlia/comparaison/Comparaison.java)

---

## 1. Résultats (deux passages)

| Client | n appels | Durée passage 1 | Durée passage 2 | Moyenne par appel |
|---|---|---|---|---|
| **RestTemplate** (séquentiel) | 1 | 540 ms | 500 ms | ~520 ms |
| **WebClient** | 1 | 1 361 ms | 1 689 ms | ~1 500 ms |
| **RestTemplate** | 6 | 1 897 ms | 1 895 ms | ~316 ms |
| **WebClient** | 6 | **350 ms** | **359 ms** | **~59 ms** |
| **RestTemplate** | 12 | 3 842 ms | 3 762 ms | ~316 ms |
| **WebClient** | 12 | **343 ms** | **355 ms** | **~29 ms** |

## 2. Trois observations contre-intuitives

### a) Le premier appel WebClient est **beaucoup plus lent**

1 361-1 689 ms pour un seul appel, contre 500-540 ms pour RestTemplate. Ce n'est **pas**
la requête : c'est l'**initialisation du moteur Reactor** (création du scheduler, du pool
de connexions réactif). Ce coût est payé **une fois**, pas à chaque appel.
→ Démarrer WebClient au démarrage de l'application, pas à la première requête utilisateur.

### b) WebClient séquentiel à 12 appels ne coûte **pas plus** que 6

6 appels : 350 ms ; 12 appels : 343 ms — le temps **n'augmente pas** avec n (plafonné par
le scheduler). Le service met 300 ms : WebClient envoie les appels **en parallèle**, donc
le temps total ≈ 1 × latence + overhead, quel que soit n (jusqu'à saturation du pool).

### c) RestTemplate est parfaitement **linéaire**

316 ms par appel × 6 = 1 897 ms, × 12 = 3 762 ms. C'est le comportement attendu d'un
client **bloquant** : chaque appel attend le précédent. 12 appels de 300 ms prennent
logiquement ~3,6 s.

## 3. Et Feign ?

Feign est **déclaratif** (`@FeignClient`) et **bloquant par défaut** : sous le capot, il
utilise un client HTTP bloquant (Apache HttpClient, OkHttp ou `HttpURLConnection`).
Ses performances sont donc **celles de RestTemplate** à volume égal, avec :

| | RestTemplate | Feign |
|---|---|---|
| Style | impératif (`getForObject`) | **interface déclarative** |
| URL | concaténée | **nom logique** (`name = "...")` |
| Intégration découverte | manuelle | **automatique** (Eureka/Consul) |
| Gestion d'erreur | code du développeur | `ErrorDecoder` centralisé |
| Asynchrone | non | non (sauf configuration supplémentaire) |

Feign **ne rend pas plus rapide** ; il rend le **code plus lisible** et centralise la
configuration (timeouts, authentification, tracing). Notre TP 19 le confirme : les
appels Feign vers `service-produit` répondaient en ~20-30 ms, exactement comme un
RestTemplate vers la même instance.

## 4. Grille de décision

| Besoin | Client recommandé |
|---|---|
| quelques appels, code simple | **RestTemplate** (ou `RestClient` en Spring 6.1+) |
| appels entre microservices avec registre | **OpenFeign** : lisibilité, retry, tracing |
| agrégation de N services, latence perçue | **WebClient** (`Flux.flatMap`) |
| application déjà réactive (WebFlux) | **WebClient** obligatoire |
| parallélisme sans Reactor | `RestClient` + `CompletableFuture` |

## 5. Ce qu'il faut retenir

1. **Le gain ne vient pas du client, mais de la concurrence.** Sur un appel isolé,
   WebClient est même **plus lent** (initialisation).
2. **Choisir selon le volume et la forme des appels**, pas selon un benchmark d'un seul cas.
3. **Un service lent restera lent** : WebClient ne réduit que la latence **d'attente**,
   pas la latence de traitement.
4. **Feign = lisibilité et intégration**, RestTemplate/WebClient = contrôle.

## 6. Limites

Même machine, un seul service cible, pas de saturation réseau mesurée. Les chiffres
illustrent un **comportement** (linéaire vs parallèle), pas une capacité absolue.