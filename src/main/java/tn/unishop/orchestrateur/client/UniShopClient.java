package tn.unishop.orchestrateur.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tn.unishop.orchestrateur.config.UniShopProperties;
import java.util.List;

/**
 * Proxy du service Web UniShop : encapsule les appels HTTP/JSON (URL, sérialisation, erreurs).
 * Les délégués BPMN ne manipulent que des objets Java.
 */
@Component
public class UniShopClient {
    private final RestClient http;
    private final ObjectMapper json;

    public UniShopClient(RestClient.Builder builder, UniShopProperties props, ObjectMapper json) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.api().timeout());
        factory.setReadTimeout(props.api().timeout());
        this.json = json;
        this.http = builder.baseUrl(props.api().baseUrl()).requestFactory(factory)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .defaultStatusHandler(HttpStatusCode::isError, (req, resp) -> {
                    UniShopDtos.Erreur e;
                    try { e = json.readValue(resp.getBody(), UniShopDtos.Erreur.class); }
                    catch (Exception parse) { e = new UniShopDtos.Erreur(resp.getStatusCode().value(), "HTTP_" + resp.getStatusCode().value(), resp.getStatusText()); }
                    throw new UniShopApiException(resp.getStatusCode().value(), e.code(), e.message());
                })
                .build();
    }

    public UniShopDtos.Produit getProduit(int id) {
        return http.get().uri("/produits/{id}", id).retrieve().body(UniShopDtos.Produit.class);
    }

    public UniShopDtos.Disponibilite verifierDisponibilite(int produitId, int quantite) {
        return http.get().uri("/produits/{id}/disponibilite?quantite={q}", produitId, quantite).retrieve().body(UniShopDtos.Disponibilite.class);
    }

    public UniShopDtos.Commande creerCommande(String nom, String email, int produitId, int quantite) {
        var body = new UniShopDtos.NouvelleCommande(new UniShopDtos.NouvelleCommande.Client(nom, email),
                List.of(new UniShopDtos.NouvelleCommande.Ligne(produitId, quantite)));
        return http.post().uri("/commandes").contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(UniShopDtos.Commande.class);
    }

    public UniShopDtos.Commande changerStatut(int commandeId, String statut) {
        return http.put().uri("/commandes/{id}/statut", commandeId).contentType(MediaType.APPLICATION_JSON)
                .body(new UniShopDtos.Statut(statut)).retrieve().body(UniShopDtos.Commande.class);
    }
}
