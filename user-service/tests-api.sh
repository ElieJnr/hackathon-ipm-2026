#!/usr/bin/env bash
# =====================================================================
# Hackathon Academique IPM 2026 - Groupe 1 - User Service
# Tests des API en ligne de commande
# =====================================================================
# Deroule le scenario complet du cahier des charges et verifie chaque
# code HTTP attendu, y compris les cas d'erreur.
#
# Prerequis : le service doit etre demarre sur http://localhost:8081
#
# Usage :
#   ./tests-api.sh
#   BASE_URL=http://localhost:8080 ./tests-api.sh   (via l'API Gateway)
# =====================================================================

set -u

BASE_URL="${BASE_URL:-http://localhost:8081}"

VERT=$'\033[0;32m'
ROUGE=$'\033[0;31m'
BLEU=$'\033[0;34m'
GRAS=$'\033[1m'
FIN=$'\033[0m'

REUSSIS=0
ECHOUES=0

titre() {
    printf '\n%s%s== %s ==%s\n' "$GRAS" "$BLEU" "$1" "$FIN"
}

# verifier <libelle> <code_attendu> <code_obtenu>
verifier() {
    if [ "$2" = "$3" ]; then
        printf '  %s[OK]%s   %-58s (HTTP %s)\n' "$VERT" "$FIN" "$1" "$3"
        REUSSIS=$((REUSSIS + 1))
    else
        printf '  %s[ECHEC]%s %-58s attendu %s, obtenu %s\n' "$ROUGE" "$FIN" "$1" "$2" "$3"
        ECHOUES=$((ECHOUES + 1))
    fi
}

# appel <METHODE> <chemin> <jeton> <corps_json>
# Ecrit le corps de la reponse dans $CORPS et retourne le code HTTP.
appel() {
    local methode="$1" chemin="$2" jeton="${3:-}" corps="${4:-}"
    local args=(-s -o /tmp/ipm_reponse.json -w '%{http_code}' -X "$methode" "${BASE_URL}${chemin}")

    [ -n "$jeton" ] && args+=(-H "Authorization: Bearer ${jeton}")
    [ -n "$corps" ] && args+=(-H 'Content-Type: application/json' -d "$corps")

    local code
    code=$(curl "${args[@]}")
    CORPS=$(cat /tmp/ipm_reponse.json)
    echo "$code"
}

# extraire <chemin.json>
extraire() {
    python3 -c "
import json, sys
d = json.load(open('/tmp/ipm_reponse.json'))
for cle in '$1'.split('.'):
    d = d[int(cle)] if cle.isdigit() else d[cle]
print(d)
" 2>/dev/null
}

printf '%s%s\n' "$GRAS" "======================================================================"
printf ' Tests des API - User Service - Hackathon IPM 2026 (Groupe 1)\n'
printf ' Cible : %s\n' "$BASE_URL"
printf '======================================================================%s\n' "$FIN"

# ---------------------------------------------------------------------
titre "1. Disponibilite du service"
# ---------------------------------------------------------------------
verifier "Le service repond a la sonde de sante" 200 "$(appel GET /actuator/health)"
verifier "La documentation OpenAPI est publiee" 200 "$(appel GET /v3/api-docs)"

# ---------------------------------------------------------------------
titre "2. Authentification"
# ---------------------------------------------------------------------
verifier "Connexion de l'administrateur" 200 \
    "$(appel POST /api/auth/login '' '{"email":"admin@ipm.sn","password":"Admin123!"}')"
JETON_ADMIN=$(extraire token)

verifier "Mot de passe incorrect refuse" 401 \
    "$(appel POST /api/auth/login '' '{"email":"admin@ipm.sn","password":"MauvaisMotDePasse"}')"
verifier "Compte inexistant refuse" 401 \
    "$(appel POST /api/auth/login '' '{"email":"inconnu@ipm.sn","password":"MauvaisMotDePasse"}')"
verifier "Adresse electronique mal formee rejetee" 400 \
    "$(appel POST /api/auth/login '' '{"email":"pas-un-email","password":"Admin123!"}')"
verifier "Acces sans jeton refuse" 401 "$(appel GET /api/users)"
verifier "Jeton a la signature invalide refuse" 401 \
    "$(appel GET /api/users 'eyJhbGciOiJIUzI1NiJ9.faux.signature')"
verifier "Consultation de son propre profil" 200 "$(appel GET /api/auth/me "$JETON_ADMIN")"

# ---------------------------------------------------------------------
titre "3. Creation d'un utilisateur et de sa carte (etapes 1 et 2)"
# ---------------------------------------------------------------------
SUFFIXE=$(date +%s)
EMAIL="test.${SUFFIXE}@ipm.sn"

verifier "Creation de l'utilisateur et generation de sa carte" 201 \
    "$(appel POST /api/users "$JETON_ADMIN" \
    "{\"firstName\":\"Fatou\",\"lastName\":\"Sarr\",\"email\":\"${EMAIL}\",\"phone\":\"+221771234567\",\"password\":\"Passer123!\"}")"
CARTE=$(extraire card.cardNumber)
SOLDE_INITIAL=$(extraire card.balance)
printf '         carte generee : %s%s%s (solde initial : %s FCFA)\n' "$GRAS" "$CARTE" "$FIN" "$SOLDE_INITIAL"

verifier "Adresse electronique en double refusee" 409 \
    "$(appel POST /api/users "$JETON_ADMIN" \
    "{\"firstName\":\"Fatou\",\"lastName\":\"Sarr\",\"email\":\"${EMAIL}\",\"password\":\"Passer123!\"}")"
verifier "Champs invalides rejetes avec le detail des erreurs" 400 \
    "$(appel POST /api/users "$JETON_ADMIN" \
    '{"firstName":"","lastName":"X","email":"pas-un-email","password":"court"}')"
verifier "Liste paginee des utilisateurs" 200 "$(appel GET '/api/users?page=0&size=5' "$JETON_ADMIN")"

# ---------------------------------------------------------------------
titre "4. Recharge du portefeuille (etape 3, appel du Payment Service)"
# ---------------------------------------------------------------------
verifier "Recharge de 5 000 FCFA" 200 \
    "$(appel POST "/api/cards/${CARTE}/credit" "$JETON_ADMIN" \
    "{\"amount\":5000,\"reference\":\"WAVE-${SUFFIXE}\",\"label\":\"Recharge Wave (simulation)\"}")"
printf '         nouveau solde : %s FCFA\n' "$(extraire newBalance)"

verifier "Rejeu de la meme recharge : aucun double credit" 200 \
    "$(appel POST "/api/cards/${CARTE}/credit" "$JETON_ADMIN" \
    "{\"amount\":5000,\"reference\":\"WAVE-${SUFFIXE}\",\"label\":\"Recharge Wave (simulation)\"}")"
printf '         solde inchange : %s FCFA (alreadyProcessed = %s)\n' "$(extraire newBalance)" "$(extraire alreadyProcessed)"

# ---------------------------------------------------------------------
titre "5. Validation du passager et debit (etapes 5 a 8)"
# ---------------------------------------------------------------------
verifier "Debit de 2 000 FCFA pour un trajet" 200 \
    "$(appel POST "/api/cards/${CARTE}/debit" "$JETON_ADMIN" \
    "{\"amount\":2000,\"reference\":\"TRIP-${SUFFIXE}\",\"label\":\"Trajet ligne 1 - Dakar / Guediawaye\"}")"
printf '         nouveau solde : %s FCFA\n' "$(extraire newBalance)"

verifier "Solde insuffisant : le trajet est refuse" 402 \
    "$(appel POST "/api/cards/${CARTE}/debit" "$JETON_ADMIN" \
    "{\"amount\":999999,\"reference\":\"TRIP-SOLDE-${SUFFIXE}\"}")"
verifier "Numero de carte inconnu" 404 \
    "$(appel POST "/api/cards/IPM000000000000/debit" "$JETON_ADMIN" \
    "{\"amount\":100,\"reference\":\"TRIP-INCONNUE-${SUFFIXE}\"}")"
verifier "Carte bloquee : le trajet est refuse" 409 \
    "$(appel POST "/api/cards/IPM202600000003/debit" "$JETON_ADMIN" \
    "{\"amount\":100,\"reference\":\"TRIP-BLOQUEE-${SUFFIXE}\"}")"
verifier "Montant nul rejete par la validation" 400 \
    "$(appel POST "/api/cards/${CARTE}/debit" "$JETON_ADMIN" \
    "{\"amount\":0,\"reference\":\"TRIP-ZERO-${SUFFIXE}\"}")"
verifier "Reference absente rejetee par la validation" 400 \
    "$(appel POST "/api/cards/${CARTE}/debit" "$JETON_ADMIN" '{"amount":500}')"

# ---------------------------------------------------------------------
titre "6. Historique de la carte (etape 9)"
# ---------------------------------------------------------------------
verifier "Consultation de l'historique" 200 "$(appel GET "/api/cards/${CARTE}/transactions" "$JETON_ADMIN")"
printf '         mouvements enregistres : %s\n' "$(extraire totalElements)"

# ---------------------------------------------------------------------
titre "7. Blocage et deblocage d'une carte"
# ---------------------------------------------------------------------
verifier "Blocage de la carte" 200 \
    "$(appel PATCH "/api/cards/${CARTE}/status" "$JETON_ADMIN" '{"status":"BLOCKED"}')"
verifier "Une carte bloquee refuse le debit" 409 \
    "$(appel POST "/api/cards/${CARTE}/debit" "$JETON_ADMIN" \
    "{\"amount\":100,\"reference\":\"TRIP-BLOCAGE-${SUFFIXE}\"}")"
verifier "Deblocage de la carte" 200 \
    "$(appel PATCH "/api/cards/${CARTE}/status" "$JETON_ADMIN" '{"status":"ACTIVE"}')"

# ---------------------------------------------------------------------
titre "8. Cloisonnement des donnees entre passagers"
# ---------------------------------------------------------------------
appel POST /api/auth/login '' "{\"email\":\"${EMAIL}\",\"password\":\"Passer123!\"}" > /dev/null
JETON_PASSAGER=$(extraire token)

verifier "Le passager consulte sa propre carte" 200 "$(appel GET /api/cards/me "$JETON_PASSAGER")"
verifier "Le passager ne peut pas administrer les utilisateurs" 403 \
    "$(appel GET /api/users "$JETON_PASSAGER")"
verifier "Le passager ne peut pas consulter la carte d'un autre" 403 \
    "$(appel GET /api/cards/IPM202600000001 "$JETON_PASSAGER")"
verifier "Le passager ne peut pas debiter une carte" 403 \
    "$(appel POST "/api/cards/${CARTE}/debit" "$JETON_PASSAGER" \
    "{\"amount\":10,\"reference\":\"FRAUDE-${SUFFIXE}\"}")"

# ---------------------------------------------------------------------
titre "9. Tableau de bord (bonus)"
# ---------------------------------------------------------------------
verifier "Consultation des indicateurs par l'administrateur" 200 "$(appel GET /api/stats "$JETON_ADMIN")"
verifier "Indicateurs refuses au passager" 403 "$(appel GET /api/stats "$JETON_PASSAGER")"

# ---------------------------------------------------------------------
printf '\n%s======================================================================%s\n' "$GRAS" "$FIN"
printf ' Resultat : %s%s reussis%s, ' "$VERT" "$REUSSIS" "$FIN"
if [ "$ECHOUES" -eq 0 ]; then
    printf '%s0 echec%s\n' "$VERT" "$FIN"
else
    printf '%s%s echec(s)%s\n' "$ROUGE" "$ECHOUES" "$FIN"
fi
printf '%s======================================================================%s\n\n' "$GRAS" "$FIN"

rm -f /tmp/ipm_reponse.json
exit $((ECHOUES > 0 ? 1 : 0))
