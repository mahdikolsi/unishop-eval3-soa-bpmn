package tn.unishop.orchestrateur.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.time.Instant;

/**
 * Tâche de service « Notifier le client », réutilisée à chaque issue du processus.
 * Le type de notification est passé en paramètre d'entrée BPMN (camunda:inputParameter name="typeNotification").
 */
@Component("notifierClientDelegate")
public class NotifierClientDelegate implements JavaDelegate {
    private static final Logger LOG = LoggerFactory.getLogger(NotifierClientDelegate.class);
    private final NotificationJournal journal;

    public NotifierClientDelegate(NotificationJournal journal) { this.journal = journal; }

    @Override public void execute(DelegateExecution ex) {
        String type = Vars.texte(ex, "typeNotification");
        String nom = Vars.texte(ex, Vars.NOM_CLIENT);
        String produit = ex.hasVariable(Vars.PRODUIT_NOM) ? Vars.texte(ex, Vars.PRODUIT_NOM) : "produit n°" + Vars.texte(ex, Vars.PRODUIT_ID);
        String message = switch (type) {
            case "CONFIRMATION" -> "Bonjour " + nom + ", votre commande #" + Vars.texte(ex, Vars.COMMANDE_ID) + " (" + Vars.texte(ex, Vars.QUANTITE)
                    + " x " + produit + ", " + Vars.texte(ex, Vars.MONTANT_TOTAL) + " TND) est confirmée.";
            case "RUPTURE_STOCK" -> "Bonjour " + nom + ", " + produit + " n'est pas disponible en quantité suffisante. Votre demande n'a pas été enregistrée.";
            case "REFUS" -> "Bonjour " + nom + ", votre demande (" + produit + ") a été refusée par notre service commercial"
                    + (ex.hasVariable("commentaire") && ex.getVariable("commentaire") != null ? " : " + ex.getVariable("commentaire") : ".");
            case "DELAI_DEPASSE" -> "Bonjour " + nom + ", votre demande (" + produit + ") n'a pas pu être validée dans les délais et a été clôturée.";
            case "PRODUIT_INTROUVABLE" -> "Bonjour " + nom + ", le produit demandé n'existe pas dans notre catalogue.";
            default -> "Bonjour " + nom + ", votre demande a été traitée (" + type + ").";
        };
        journal.envoyer(new NotificationJournal.Notification(Instant.now(), ex.getProcessInstanceId(), Vars.texte(ex, Vars.EMAIL_CLIENT), type, message));
        ex.setVariable("issue", type);
        LOG.info("[{}] Notification {} -> {} : {}", ex.getProcessInstanceId(), type, Vars.texte(ex, Vars.EMAIL_CLIENT), message);
    }
}
