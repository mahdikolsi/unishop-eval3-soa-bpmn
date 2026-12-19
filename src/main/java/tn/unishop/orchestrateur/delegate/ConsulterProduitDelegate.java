package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.BpmnError;
import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.unishop.orchestrateur.client.UniShopApiException;
import tn.unishop.orchestrateur.client.UniShopClient;
import tn.unishop.orchestrateur.config.UniShopProperties;
import java.math.BigDecimal;

/** Tâche de service « Consulter le produit » -> GET /api/produits/{id}. */
@Component("consulterProduitDelegate")
public class ConsulterProduitDelegate implements JavaDelegate {
    private static final Logger LOG = LoggerFactory.getLogger(ConsulterProduitDelegate.class);
    private final UniShopClient unishop;
    private final UniShopProperties props;

    public ConsulterProduitDelegate(UniShopClient unishop, UniShopProperties props) { this.unishop = unishop; this.props = props; }

    @Override public void execute(DelegateExecution ex) {
        int produitId = Vars.entier(ex, Vars.PRODUIT_ID);
        int quantite = Vars.entier(ex, Vars.QUANTITE);
        try {
            var p = unishop.getProduit(produitId);
            BigDecimal montant = p.prix().multiply(BigDecimal.valueOf(quantite));
            ex.setVariable(Vars.PRODUIT_NOM, p.nom());
            ex.setVariable(Vars.PRIX_UNITAIRE, p.prix().doubleValue());
            ex.setVariable(Vars.MONTANT_ESTIME, montant.doubleValue());
            ex.setVariable(Vars.SEUIL_VALIDATION, props.seuilValidation().doubleValue());
            ex.setVariable("resumeDemande", quantite + " x " + p.nom() + " = " + montant + " TND (client : "
                    + Vars.texte(ex, Vars.NOM_CLIENT) + " <" + Vars.texte(ex, Vars.EMAIL_CLIENT) + ">)");
            LOG.info("[{}] Produit {} « {} » x{} = {} TND", ex.getProcessInstanceId(), produitId, p.nom(), quantite, montant);
        } catch (UniShopApiException e) {
            if (e.getStatus() == 404) throw new BpmnError("PRODUIT_INTROUVABLE", e.getMessage());
            throw e;
        }
    }
}
