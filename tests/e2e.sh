#!/usr/bin/env bash
# ============================================================
# Test de bout en bout de l'orchestration SOA :
#   orchestrateur Camunda (8090)  --REST-->  UniShop v2 sur Tomcat (8080)  -->  MySQL
# Chaque scénario parcourt un chemin différent du processus BPMN.
# ============================================================
ORCH="${ORCH:-http://localhost:8090}"
API="${API:-http://localhost:8080/UniShop/api}"
J='Content-Type: application/json'
PASS=0; FAIL=0
ok() { PASS=$((PASS+1)); echo -e "  \033[32m[OK]\033[0m $*"; }
ko() { FAIL=$((FAIL+1)); echo -e "  \033[31m[KO]\033[0m $*"; }
field() { python3 -c "import sys,json; d=json.load(sys.stdin); print(eval('d'+sys.argv[1]))" "$1"; }

demarrer() { # nom email produitId quantite -> JSON de suivi
  curl -s -X POST -H "$J" "$ORCH/orchestrateur/commandes" \
    -d "{\"nomClient\":\"$1\",\"emailClient\":\"$2\",\"produitId\":$3,\"quantite\":$4}"
}
suivi() { sleep "${2:-1}"; curl -s "$ORCH/orchestrateur/commandes/$1"; }
tache() { curl -s "$ORCH/engine-rest/task?processInstanceId=$1" | field "[0]['id']"; }
completer() { # taskId approuvee commentaire
  curl -s -o /dev/null -w '%{http_code}' -X POST -H "$J" "$ORCH/engine-rest/task/$1/complete" \
    -d "{\"variables\":{\"approuvee\":{\"value\":$2,\"type\":\"Boolean\"},\"commentaire\":{\"value\":\"$3\",\"type\":\"String\"}}}"
}
stock() { curl -s "$API/produits/$1" | field "['stock']"; }

echo "Orchestrateur : $ORCH   ·   Service UniShop : $API"

echo; echo "Scénario 1 — petite commande (2 x Souris = 99,80 TND < seuil 500) : traitement automatique"
s0=$(stock 2)
PI=$(demarrer "Amira Ben Salah" "amira@insat.tn" 2 2 | field "['processInstanceId']")
R=$(suivi "$PI" 2); echo "  étapes : $(field "['etapes']" <<<"$R")"
[ "$(field "['etat']" <<<"$R")" = "COMPLETED" ] && ok "instance terminée" || ko "état $(field "['etat']" <<<"$R")"
CMD=$(field "['variables']['commandeId']" <<<"$R")
[ "$(curl -s "$API/commandes/$CMD" | field "['statut']")" = "VALIDEE" ] && ok "commande UniShop #$CMD au statut VALIDEE" || ko "statut UniShop"
[ "$(stock 2)" = "$((s0-2))" ] && ok "stock UniShop $s0 -> $(stock 2)" || ko "stock"
[ "$(field "['businessKey']" <<<"$R")" = "CMD-$CMD" ] && ok "clé métier CMD-$CMD" || ko "clé métier"

echo; echo "Scénario 2 — grosse commande (1 x Ordinateur = 1899 TND) : validation par le service commercial"
PI=$(demarrer "Youssef Trabelsi" "youssef@insat.tn" 1 1 | field "['processInstanceId']")
R=$(suivi "$PI")
[ "$(field "['etat']" <<<"$R")" = "ACTIVE" ] && ok "instance en attente de la tâche humaine" || ko "état"
T=$(tache "$PI"); echo "  tâche : $(curl -s "$ORCH/engine-rest/task/$T" | field "['name']") (groupe commerciaux)"
[ "$(curl -s "$API/commandes" | python3 -c "import sys,json; print(sum(1 for c in json.load(sys.stdin) if c['client']['email']=='youssef@insat.tn'))")" = "0" ] \
  && ok "aucune commande créée avant la décision" || ko "commande créée trop tôt"
[ "$(completer "$T" true 'Client fid\u00e8le')" = "204" ] && ok "tâche complétée : approuvée" || ko "complétion"
R=$(suivi "$PI" 2); echo "  étapes : $(field "['etapes']" <<<"$R")"
[ "$(field "['etat']" <<<"$R")" = "COMPLETED" ] && [ "$(field "['variables']['statutCommande']" <<<"$R")" = "VALIDEE" ] \
  && ok "commande #$(field "['variables']['commandeId']" <<<"$R") enregistrée et validée" || ko "issue"

echo; echo "Scénario 3 — grosse commande refusée"
PI=$(demarrer "Test Refus" "refus@insat.tn" 1 2 | field "['processInstanceId']")
sleep 1; completer "$(tache "$PI")" false 'Plafond client d\u00e9pass\u00e9' >/dev/null
R=$(suivi "$PI"); echo "  étapes : $(field "['etapes']" <<<"$R")"
[ "$(field "['variables']['issue']" <<<"$R")" = "REFUS" ] && [ "$(field "['variables'].get('commandeId')" <<<"$R")" = "None" ] \
  && ok "refus notifié, aucune commande créée dans UniShop" || ko "refus"

echo; echo "Scénario 4 — rupture de stock (100 x Casque audio, stock 18)"
R=$(suivi "$(demarrer "Test Stock" "stock@insat.tn" 4 100 | field "['processInstanceId']")")
echo "  étapes : $(field "['etapes']" <<<"$R")"
[ "$(field "['variables']['issue']" <<<"$R")" = "RUPTURE_STOCK" ] && ok "branche « Non » de la passerelle Stock suffisant ?" || ko "rupture"
[ "$(stock 4)" = "18" ] && ok "stock inchangé (18)" || ko "stock modifié"

echo; echo "Scénario 5 — produit inexistant (id 999) : erreur BPMN PRODUIT_INTROUVABLE (HTTP 404 du service)"
R=$(suivi "$(demarrer "Test Produit" "p@insat.tn" 999 1 | field "['processInstanceId']")")
echo "  étapes : $(field "['etapes']" <<<"$R")"
[ "$(field "['variables']['issue']" <<<"$R")" = "PRODUIT_INTROUVABLE" ] && ok "événement d'erreur intermédiaire déclenché" || ko "erreur BPMN"

echo; echo "Notifications envoyées (service simulé) :"
curl -s "$ORCH/orchestrateur/notifications" | python3 -c "
import sys,json
for n in json.load(sys.stdin)[:5]: print('  -', n['type'].ljust(20), n['destinataire'].ljust(18), n['message'][:90])"

echo; echo "Historique du moteur (Cockpit) :"
curl -s "$ORCH/engine-rest/history/process-instance?processDefinitionKey=traitement-commande" | python3 -c "
import sys,json
for p in json.load(sys.stdin): print('  -', p['id'][:8], p['state'].ljust(10), (p['businessKey'] or '-').ljust(8), str(p.get('durationInMillis')) + ' ms')"

echo; echo "Résultat : $PASS réussis, $FAIL échoués"
[ "$FAIL" -eq 0 ]
