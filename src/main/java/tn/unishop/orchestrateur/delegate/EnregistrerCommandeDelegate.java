package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.BpmnError;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.UniShopApiException;
import tn.unishop.orchestrateur.client.UniShopClient;

/**
 * Tâche de service « Enregistrer la commande » -> POST /api/commandes.
 * Le stock a pu changer depuis la vérification : un 409 STOCK_INSUFFISANT devient une erreur BPMN modélisée.
 */
@Component("enregistrerCommandeDelegate")
public class EnregistrerCommandeDelegate implements JavaDelegate {
    private static final Logger LOG = LoggerFactory.getLogger(EnregistrerCommandeDelegate.class);
    private final UniShopClient unishop;

    public EnregistrerCommandeDelegate(UniShopClient unishop) { this.unishop = unishop; }

    @Override public void execute(DelegateExecution ex) {
        try {
            var c = unishop.creerCommande(Vars.texte(ex, Vars.NOM_CLIENT), Vars.texte(ex, Vars.EMAIL_CLIENT),
                    Vars.entier(ex, Vars.PRODUIT_ID), Vars.entier(ex, Vars.QUANTITE));
            ex.setVariable(Vars.COMMANDE_ID, c.id());
            ex.setVariable(Vars.STATUT_COMMANDE, c.statut());
            ex.setVariable(Vars.MONTANT_TOTAL, c.montantTotal().doubleValue());
            ex.setProcessBusinessKey("CMD-" + c.id());
            LOG.info("[{}] Commande #{} créée ({} TND, {})", ex.getProcessInstanceId(), c.id(), c.montantTotal(), c.statut());
        } catch (UniShopApiException e) {
            if ("STOCK_INSUFFISANT".equals(e.getCode())) throw new BpmnError("STOCK_INSUFFISANT", e.getMessage());
            if (e.isMetier()) throw new BpmnError("COMMANDE_REFUSEE", e.getMessage());
            throw e;
        }
    }
}
