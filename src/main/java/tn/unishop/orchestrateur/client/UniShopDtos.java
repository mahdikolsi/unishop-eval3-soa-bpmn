package tn.unishop.orchestrateur.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.List;

/** Contrats d'échange avec le service UniShop (copie côté consommateur : couplage faible, champs inconnus ignorés). */
public final class UniShopDtos {
    private UniShopDtos() { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Produit(int id, String nom, BigDecimal prix, String categorie, int stock) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Disponibilite(int produitId, String nom, int quantiteDemandee, int stock, boolean disponible) { }

    public record NouvelleCommande(Client client, List<Ligne> lignes) {
        public record Client(String nom, String email) { }
        public record Ligne(int produitId, int quantite) { }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Commande(int id, String statut, BigDecimal montantTotal) { }

    public record Statut(String statut) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Erreur(int status, String code, String message) { }
}
