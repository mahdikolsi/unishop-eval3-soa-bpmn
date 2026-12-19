package tn.unishop.orchestrateur.web;

import org.camunda.bpm.engine.HistoryService;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.history.HistoricActivityInstance;
import org.camunda.bpm.engine.history.HistoricVariableInstance;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.unishop.orchestrateur.delegate.NotificationJournal;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service composite exposé par l'orchestrateur : « traiter une commande ».
 * Le client n'appelle plus UniShop directement : il démarre le processus métier, qui coordonne les services.
 */
@RestController
@RequestMapping("/orchestrateur")
public class OrchestrateurController {
    public static final String PROCESS_KEY = "traitement-commande";
    private final RuntimeService runtime;
    private final HistoryService history;
    private final NotificationJournal journal;

    public OrchestrateurController(RuntimeService runtime, HistoryService history, NotificationJournal journal) {
        this.runtime = runtime; this.history = history; this.journal = journal;
    }

    public record DemandeCommande(String nomClient, String emailClient, long produitId, long quantite) { }

    @PostMapping("/commandes")
    public ResponseEntity<Map<String, Object>> demarrer(@RequestBody DemandeCommande d) {
        var pi = runtime.startProcessInstanceByKey(PROCESS_KEY, Map.of(
                "nomClient", d.nomClient(), "emailClient", d.emailClient(), "produitId", d.produitId(), "quantite", d.quantite()));
        return ResponseEntity.created(URI.create("/orchestrateur/commandes/" + pi.getId()))
                .body(suivi(pi.getId()));
    }

    /** Suivi d'une instance : état, étapes parcourues et variables (depuis l'historique du moteur). */
    @GetMapping("/commandes/{processInstanceId}")
    public Map<String, Object> suivi(@PathVariable String processInstanceId) {
        var hpi = history.createHistoricProcessInstanceQuery().processInstanceId(processInstanceId).singleResult();
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("processInstanceId", processInstanceId);
        r.put("businessKey", hpi == null ? null : hpi.getBusinessKey());
        r.put("etat", hpi == null ? "INCONNU" : hpi.getState());
        r.put("etapes", history.createHistoricActivityInstanceQuery().processInstanceId(processInstanceId)
                .orderByHistoricActivityInstanceStartTime().asc().orderPartiallyByOccurrence().asc().list().stream()
                .filter(a -> a.getActivityName() != null).map(HistoricActivityInstance::getActivityName).toList());
        Map<String, Object> vars = new LinkedHashMap<>();
        for (HistoricVariableInstance v : history.createHistoricVariableInstanceQuery().processInstanceId(processInstanceId)
                .orderByVariableName().asc().list()) vars.put(v.getName(), v.getValue());
        r.put("variables", vars);
        return r;
    }

    @GetMapping("/notifications")
    public List<NotificationJournal.Notification> notifications() { return journal.toutes(); }
}
