package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.UniShopClient;

/** Tâche de service « Vérifier la disponibilité » -> GET /api/produits/{id}/disponibilite?quantite=n. */
@Component("verifierStockDelegate")
public class VerifierStockDelegate implements JavaDelegate {
    private static final Logger LOG = LoggerFactory.getLogger(VerifierStockDelegate.class);
    private final UniShopClient unishop;

    public VerifierStockDelegate(UniShopClient unishop) { this.unishop = unishop; }

    @Override public void execute(DelegateExecution ex) {
        var d = unishop.verifierDisponibilite(Vars.entier(ex, Vars.PRODUIT_ID), Vars.entier(ex, Vars.QUANTITE));
        ex.setVariable(Vars.STOCK_DISPONIBLE, d.disponible());
        ex.setVariable(Vars.STOCK_ACTUEL, d.stock());
        LOG.info("[{}] Stock de « {} » : {} (demandé {}) -> disponible={}", ex.getProcessInstanceId(), d.nom(), d.stock(), d.quantiteDemandee(), d.disponible());
    }
}
