package tn.unishop.orchestrateur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Orchestrateur SOA de UniShop : moteur Camunda 7 embarqué.
 * Le processus BPMN (src/main/resources/traitement-commande.bpmn) est déployé automatiquement au démarrage.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class OrchestrateurApplication {
    public static void main(String[] args) { SpringApplication.run(OrchestrateurApplication.class, args); }
}
