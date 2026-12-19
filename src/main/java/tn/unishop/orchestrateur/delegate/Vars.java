package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;

/** Noms des variables du processus et conversions (les formulaires Camunda produisent des Long). */
final class Vars {
    static final String NOM_CLIENT = "nomClient", EMAIL_CLIENT = "emailClient", PRODUIT_ID = "produitId", QUANTITE = "quantite";
    static final String PRODUIT_NOM = "produitNom", PRIX_UNITAIRE = "prixUnitaire", MONTANT_ESTIME = "montantEstime",
            SEUIL_VALIDATION = "seuilValidation", STOCK_DISPONIBLE = "stockDisponible", STOCK_ACTUEL = "stockActuel",
            COMMANDE_ID = "commandeId", STATUT_COMMANDE = "statutCommande", MONTANT_TOTAL = "montantTotal";

    private Vars() { }

    static int entier(DelegateExecution ex, String nom) {
        Object v = ex.getVariable(nom);
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s && !s.isBlank()) return Integer.parseInt(s.trim());
        throw new IllegalArgumentException("Variable de processus manquante ou invalide : " + nom);
    }

    static String texte(DelegateExecution ex, String nom) {
        Object v = ex.getVariable(nom);
        return v == null ? null : v.toString();
    }
}
