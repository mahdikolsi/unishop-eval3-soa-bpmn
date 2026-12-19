package tn.unishop.orchestrateur.config;

import org.camunda.bpm.engine.IdentityService;
import org.camunda.bpm.engine.identity.Group;
import org.camunda.bpm.engine.identity.User;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Crée le groupe « commerciaux » (acteurs de la tâche humaine) et un utilisateur de démonstration. */
@Component
public class IdentityInitializer {
    public static final String GROUPE = "commerciaux";
    private final IdentityService identity;

    public IdentityInitializer(IdentityService identity) { this.identity = identity; }

    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        if (identity.createGroupQuery().groupId(GROUPE).count() == 0) {
            Group g = identity.newGroup(GROUPE);
            g.setName("Service commercial");
            g.setType("WORKFLOW");
            identity.saveGroup(g);
        }
        if (identity.createUserQuery().userId("commercial").count() == 0) {
            User u = identity.newUser("commercial");
            u.setFirstName("Sami"); u.setLastName("Commercial"); u.setEmail("commercial@unishop.tn");
            u.setPassword("commercial");
            identity.saveUser(u);
            identity.createMembership("commercial", GROUPE);
        }
        if (identity.createUserQuery().userId("demo").memberOfGroup(GROUPE).count() == 0
                && identity.createUserQuery().userId("demo").count() == 1) {
            identity.createMembership("demo", GROUPE);
        }
    }
}
