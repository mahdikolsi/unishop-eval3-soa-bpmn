package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.UniShopClient;

/**
 * Tâche de service « Confirmer la commande » -> PUT /api/commandes/{id}/statut {"statut":"VALIDEE"}.
 * Exécutée de façon asynchrone avec rejeu (R3/PT10S) : l'opération est idempotente côté UniShop,
 * un rejeu après une panne réseau est donc sans danger.
 */
@Component("confirmerCommandeDelegate")
public class ConfirmerCommandeDelegate implements JavaDelegate {
    private static final Logger LOG = LoggerFactory.getLogger(ConfirmerCommandeDelegate.class);
    private final UniShopClient unishop;

    public ConfirmerCommandeDelegate(UniShopClient unishop) { this.unishop = unishop; }

    @Override public void execute(DelegateExecution ex) {
        var c = unishop.changerStatut(Vars.entier(ex, Vars.COMMANDE_ID), "VALIDEE");
        ex.setVariable(Vars.STATUT_COMMANDE, c.statut());
        LOG.info("[{}] Commande #{} -> {}", ex.getProcessInstanceId(), c.id(), c.statut());
    }
}
