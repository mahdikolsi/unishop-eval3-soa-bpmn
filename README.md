# Évaluation 3 — Architecture SOA : orchestration BPMN 2.0 des services UniShop

**Auteur :** Kolsi Mahdi — DS Architecture logicielle, application UniShop

L'API REST de l'évaluation 2 devient un **fournisseur de services**. Un **orchestrateur Camunda 7.24** embarqué dans
Spring Boot 3.5 (approche du support DZone) exécute le processus métier `traitement-commande`. Ce processus consomme les
services UniShop et coordonne systèmes et acteurs humains (approche du TP2 INSAT : tâches de service, tâche utilisateur, formulaires, Cockpit/Tasklist).

![Processus](docs/traitement-commande.png)

## Rôles SOA
| Rôle | Composant |
|---|---|
| Fournisseur de services | UniShop v2 (Tomcat, `/UniShop/api`) : produits, disponibilité, commandes, statut |
| Consommateur / proxy | `UniShopClient` (Spring `RestClient`) : URL, JSON, traduction des erreurs HTTP en `UniShopApiException` |
| Orchestrateur | moteur Camunda : passerelles, erreurs BPMN, timer, tâche humaine, rejeux, historique |
| Service composite exposé | `POST /orchestrateur/commandes` (démarre le processus), `GET /orchestrateur/commandes/{id}` (suivi) |
| Contrat d'erreur | code stable de l'API (`STOCK_INSUFFISANT`, `RESSOURCE_INTROUVABLE`) → `BpmnError` modélisée dans le diagramme |

## Processus `traitement-commande`
1. **Consulter le produit** → `GET /produits/{id}` (404 ⇒ erreur BPMN *Produit introuvable*)
2. **Vérifier la disponibilité** → `GET /produits/{id}/disponibilite` ; passerelle *Stock suffisant ?*
3. Passerelle *Montant > seuil (500 TND) ?* ⇒ tâche humaine **Valider la commande** (groupe `commerciaux`, timer 2 jours)
4. **Enregistrer la commande** → `POST /commandes` (409 ⇒ erreur BPMN *Stock insuffisant* : le stock a changé entre-temps)
5. **Confirmer la commande** → `PUT /commandes/{id}/statut` : **asynchrone, 3 rejeux** (opération idempotente), incident Cockpit si le service reste indisponible
6. **Notifier le client** (service simulé, réutilisé à chaque issue via un paramètre d'entrée `typeNotification`)

## Lancer
```bash
# 1. UniShop v2 déployé sur Tomcat (évaluation 2) : http://localhost:8080/UniShop/api/health
# 2. Orchestrateur
mvn clean package                 # + 8 tests du processus
java -jar target/unishop-orchestrateur-3.0.0.jar      # UNISHOP_API_URL pour changer l'URL du service
```
| URL | Usage |
|---|---|
| http://localhost:8090/camunda/app/cockpit/ | supervision (demo / demo) |
| http://localhost:8090/camunda/app/tasklist/ | tâches humaines (commercial / commercial), démarrage via formulaire |
| http://localhost:8090/engine-rest | API REST du moteur |
| `POST http://localhost:8090/orchestrateur/commandes` | `{"nomClient":"…","emailClient":"…","produitId":1,"quantite":2}` |

## Tests
* `mvn test` : 8 scénarios (chaque chemin du diagramme, ordre des appels, aucune commande créée avant décision, timer, rejeux → incident → reprise sans recréer la commande).
* `tests/e2e.sh` : 5 scénarios réels orchestrateur → Tomcat → MySQL, **12/12**.
* Preuves : `preuves/*.jpg` (captures prises sur mon PC Windows, machine MAHDI), `preuves/logs/`.
