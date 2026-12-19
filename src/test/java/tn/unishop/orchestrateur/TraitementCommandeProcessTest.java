package tn.unishop.orchestrateur;

import org.camunda.bpm.engine.ProcessEngine;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.unishop.orchestrateur.client.UniShopApiException;
import tn.unishop.orchestrateur.client.UniShopClient;
import tn.unishop.orchestrateur.client.UniShopDtos;
import tn.unishop.orchestrateur.delegate.NotificationJournal;
import java.math.BigDecimal;
import java.util.Map;

import org.assertj.core.api.Assertions;
import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests du processus BPMN : chaque chemin du diagramme est parcouru, les services UniShop sont simulés.
 * On vérifie l'orchestration (ordre des appels, branches, erreurs BPMN, tâche humaine, timer, rejeu).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
class TraitementCommandeProcessTest {

    @Autowired ProcessEngine processEngine;
    @Autowired RuntimeService runtime;
    @Autowired NotificationJournal journal;
    @MockitoBean UniShopClient unishop;

    @BeforeEach void setUp() {
        init(processEngine);
        reset(unishop);
        when(unishop.getProduit(2)).thenReturn(new UniShopDtos.Produit(2, "Souris sans fil", new BigDecimal("49.90"), "Accessoires", 40));
        when(unishop.getProduit(1)).thenReturn(new UniShopDtos.Produit(1, "Ordinateur portable", new BigDecimal("1899.00"), "Informatique", 12));
        when(unishop.getProduit(99)).thenThrow(new UniShopApiException(404, "RESSOURCE_INTROUVABLE", "Produit 99 introuvable."));
        when(unishop.verifierDisponibilite(anyInt(), anyInt())).thenAnswer(a ->
                new UniShopDtos.Disponibilite(a.getArgument(0), "P", a.getArgument(1), 12, (int) a.getArgument(1) <= 12));
        when(unishop.creerCommande(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new UniShopDtos.Commande(7, "EN_ATTENTE", new BigDecimal("99.80")));
        when(unishop.changerStatut(7, "VALIDEE")).thenReturn(new UniShopDtos.Commande(7, "VALIDEE", new BigDecimal("99.80")));
    }

    private ProcessInstance demarrer(long produitId, long quantite) {
        return runtime.startProcessInstanceByKey("traitement-commande", Map.of(
                "nomClient", "Amira Ben Salah", "emailClient", "amira@insat.tn", "produitId", produitId, "quantite", quantite));
    }

    @Test void petiteCommandeTraiteeSansInterventionHumaine() {
        ProcessInstance pi = demarrer(2, 2);   // 99,80 TND < seuil 500
        assertThat(pi).isWaitingAt("Task_Confirmer");          // asyncBefore : point de reprise transactionnel
        execute(job(pi));
        assertThat(pi).isEnded()
                .hasPassedInOrder("Task_ConsulterProduit", "Task_VerifierStock", "Task_Enregistrer", "Task_Confirmer", "Task_NotifierConfirmation", "End_Confirmee")
                .hasNotPassed("UserTask_Valider")
                .variables().containsEntry("commandeId", 7).containsEntry("statutCommande", "VALIDEE").containsEntry("issue", "CONFIRMATION");
        Assertions.assertThat(historyService().createHistoricProcessInstanceQuery().processInstanceId(pi.getId())
                .singleResult().getBusinessKey()).isEqualTo("CMD-7");   // clé métier = n° de commande UniShop
        var ordre = inOrder(unishop);
        ordre.verify(unishop).getProduit(2);
        ordre.verify(unishop).verifierDisponibilite(2, 2);
        ordre.verify(unishop).creerCommande("Amira Ben Salah", "amira@insat.tn", 2, 2);
        ordre.verify(unishop).changerStatut(7, "VALIDEE");
    }

    @Test void grosseCommandeApprouveeParUnCommercial() {
        ProcessInstance pi = demarrer(1, 2);   // 3798 TND > seuil
        assertThat(pi).isWaitingAt("UserTask_Valider");
        assertThat(task(pi)).hasCandidateGroup("commerciaux");
        assertThat(pi).variables().containsKey("resumeDemande");
        verify(unishop, never()).creerCommande(any(), any(), anyInt(), anyInt());   // rien n'est créé avant la décision
        complete(task(pi), withVariables("approuvee", true, "commentaire", "OK"));
        execute(job(pi));
        assertThat(pi).isEnded().hasPassed("UserTask_Valider", "Task_Enregistrer", "End_Confirmee");
    }

    @Test void grosseCommandeRefusee() {
        ProcessInstance pi = demarrer(1, 2);
        complete(task(pi), withVariables("approuvee", false, "commentaire", "Client à vérifier"));
        assertThat(pi).isEnded().hasPassed("Task_NotifierRefus", "End_Refusee").hasNotPassed("Task_Enregistrer");
        Assertions.assertThat(journal.toutes().get(0).message()).contains("Client à vérifier");
        verify(unishop, never()).creerCommande(any(), any(), anyInt(), anyInt());
    }

    @Test void validationNonFaiteDansLesDelais() {
        ProcessInstance pi = demarrer(1, 2);
        assertThat(pi).isWaitingAt("UserTask_Valider");
        execute(job(pi));                         // déclenche le timer de 2 jours
        assertThat(pi).isEnded().hasPassed("Boundary_Delai", "Task_NotifierDelai", "End_Delai");
    }

    @Test void stockInsuffisantDetecteAvantCreation() {
        ProcessInstance pi = demarrer(2, 50);
        assertThat(pi).isEnded().hasPassed("Task_NotifierRupture", "End_Rupture")
                .variables().containsEntry("stockDisponible", false).containsEntry("issue", "RUPTURE_STOCK");
        verify(unishop, never()).creerCommande(any(), any(), anyInt(), anyInt());
    }

    @Test void produitIntrouvableEstUneErreurBpmn() {
        ProcessInstance pi = demarrer(99, 1);
        assertThat(pi).isEnded().hasPassed("Boundary_ProduitIntrouvable", "End_Rejetee").hasNotPassed("Task_VerifierStock");
    }

    @Test void stockEpuiseEntreLaVerificationEtLaCreation() {
        when(unishop.creerCommande(anyString(), anyString(), anyInt(), anyInt()))
                .thenThrow(new UniShopApiException(409, "STOCK_INSUFFISANT", "Stock insuffisant"));
        ProcessInstance pi = demarrer(2, 2);
        assertThat(pi).isEnded().hasPassed("Boundary_StockModifie", "Task_NotifierRuptureCreation", "End_RuptureCreation")
                .hasNotPassed("Task_Confirmer");
    }

    @Test void panneTechniqueAuMomentDeLaConfirmationCreeUnIncidentApresLesRejeux() {
        when(unishop.changerStatut(7, "VALIDEE")).thenThrow(new UniShopApiException(503, "HTTP_503", "Service indisponible"));
        ProcessInstance pi = demarrer(2, 2);
        for (int i = 0; i < 3; i++) {
            try { execute(job(pi)); } catch (Exception attendu) { /* échec du job : le moteur décrémente les rejeux */ }
        }
        Assertions.assertThat(job(pi).getRetries()).isZero();
        Assertions.assertThat(runtime.createIncidentQuery().processInstanceId(pi.getId()).count()).isEqualTo(1);
        assertThat(pi).isNotEnded().isWaitingAt("Task_Confirmer");
        // Service rétabli : l'exploitant relance le job (Cockpit « Retry ») et le processus reprend là où il s'était arrêté
        reset(unishop);
        when(unishop.changerStatut(7, "VALIDEE")).thenReturn(new UniShopDtos.Commande(7, "VALIDEE", new BigDecimal("99.80")));
        managementService().setJobRetries(job(pi).getId(), 1);
        execute(job(pi));
        assertThat(pi).isEnded().hasPassed("End_Confirmee");
        verify(unishop, never()).creerCommande(any(), any(), anyInt(), anyInt()); // la commande n'est pas recréée
    }
}
