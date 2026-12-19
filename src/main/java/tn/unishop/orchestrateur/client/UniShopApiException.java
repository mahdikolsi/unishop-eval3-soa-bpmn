package tn.unishop.orchestrateur.client;

/** Erreur fonctionnelle renvoyée par le service UniShop (porte le code d'erreur stable de l'API). */
public class UniShopApiException extends RuntimeException {
    private final int status;
    private final String code;

    public UniShopApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() { return status; }
    public String getCode() { return code; }
    /** 4xx = erreur métier (à modéliser dans le BPMN) ; 5xx/réseau = incident technique (rejeu automatique). */
    public boolean isMetier() { return status >= 400 && status < 500; }
}
