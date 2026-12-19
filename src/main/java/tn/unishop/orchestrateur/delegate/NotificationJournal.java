package tn.unishop.orchestrateur.delegate;

import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Service de notification simulé (à remplacer par un service d'e-mail/SMS) : garde l'historique en mémoire. */
@Component
public class NotificationJournal {
    public record Notification(Instant date, String processInstanceId, String destinataire, String type, String message) { }

    private final List<Notification> notifications = Collections.synchronizedList(new ArrayList<>());

    public void envoyer(Notification n) { notifications.add(0, n); }
    public List<Notification> toutes() { synchronized (notifications) { return List.copyOf(notifications); } }
}
