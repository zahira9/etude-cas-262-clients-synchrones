# Étude de cas 262 — Clients synchrones : RestTemplate vs Feign vs WebClient

Comparaison **mesurée** des trois clients Spring sur le même service (latence servie
300 ms), avec deux passages reproductibles.

📄 **[Étude complète](docs/ETUDE-CAS-262-clients-synchrones.md)**

## Aperçu

![Comparaison](docs/screenshots/clients-comparaison.png)

| Client | 1 appel | 6 appels | 12 appels |
|---|---|---|---|
| RestTemplate (séquentiel) | 500 ms | 1 895 ms | 3 762 ms |
| WebClient (parallèle) | **1 689 ms** | **359 ms** | **355 ms** |

## Reproduire

```powershell
java -jar ../tp20-21-clients-rest/service-voiture/target/service-voiture.jar   # 8185
cd comparaison
mvn -q org.codehaus.mojo:exec-maven-plugin:3.2.0:java -Dexec.mainClass=ma.uca.mlia.comparaison.Comparaison
```

## Trois enseignements

1. le **premier** appel WebClient est plus lent (initialisation Reactor) — ne pas mesurer sur un seul appel ;
2. WebClient parallèle : le temps **ne croît pas** avec n (6 et 12 appels ≈ 350 ms) ;
3. RestTemplate est **linéaire** (≈ 316 ms par appel) — c'est le comportement d'un client bloquant.

**Feign** n'accélère rien (il est bloquant) : il apporte la **lisibilité** et l'intégration
au registre de découverte.