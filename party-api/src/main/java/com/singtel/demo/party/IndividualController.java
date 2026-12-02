package com.singtel.demo.party;

import com.singtel.demo.party.Tmf632.Individual;
import com.singtel.demo.party.workflow.NewPartyCreateAccountWorkflow;
import com.singtel.demo.party.workflow.NewPartyCreateAccountWorkflow.Input;
import io.dapr.workflows.client.DaprWorkflowClient;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * TMF632 front door for the "New Party Create Account" use case. One TMF API, several
 * downstream domain APIs behind it (party-registry, identity-api).
 *
 * <ul>
 *   <li>POST .../individual: synchronous orchestration, returns once the account exists.</li>
 *   <li>POST .../individual?mode=workflow: the same steps as a durable Dapr Workflow, which
 *       then waits for the customer to verify their email and undoes everything if they don't.</li>
 * </ul>
 */
@RestController
@RequestMapping("/tmf-api/partyManagement/v5/individual")
public class IndividualController {
  private static final Logger log = LoggerFactory.getLogger(IndividualController.class);
  static final String PORTAL_USER = "PortalUser";

  private final Downstream downstream;
  private final PartyEvents events;
  private final DaprWorkflowClient workflows;

  public IndividualController(Downstream downstream, PartyEvents events, DaprWorkflowClient workflows) {
    this.downstream = downstream;
    this.events = events;
    this.workflows = workflows;
  }

  @PostMapping
  public ResponseEntity<Individual> create(@RequestBody Individual request,
                                           @RequestParam(defaultValue = "sync") String mode,
                                           @RequestParam(defaultValue = "86400") long verifyWithinSeconds) {
    Individual party = request.withId("IND-" + UUID.randomUUID().toString().substring(0, 6)).withStatus("initialized");
    String email = party.email().emailAddress();

    if ("workflow".equals(mode)) {
      // The party ID is the workflow instance ID: callbacks (email verified) find it by business key.
      workflows.scheduleNewWorkflow(NewPartyCreateAccountWorkflow.class, new Input(party, verifyWithinSeconds), party.id());
      log.info("individual {} onboarding scheduled as workflow", party.id());
      return ResponseEntity.status(HttpStatus.ACCEPTED).body(party);
    }

    downstream.createPerson(party);
    downstream.addContactMedium(party.id(), party.email());
    downstream.assignRole(party.id(), PORTAL_USER);
    Individual created = party.withLoginId(downstream.createIdentity(party.id(), email));
    events.publish("IndividualCreateEvent", created);
    log.info("individual {} created", created.id());
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  /** Workflow status. `dapr workflow history <id> -a party-api` shows every step. */
  @GetMapping("/{id}")
  public Map<String, Object> get(@PathVariable String id) {
    var state = workflows.getWorkflowState(id, true);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("id", id);
    if (state == null) {
      body.put("runtimeStatus", "NOT_FOUND");
      return body;
    }
    body.put("runtimeStatus", state.getRuntimeStatus());
    body.put("lastUpdatedAt", state.getLastUpdatedAt());
    if (state.isCompleted()) {
      body.put("individual", state.readOutputAs(Individual.class));
    }
    return body;
  }

  /** The link in the verification email lands here. */
  @PostMapping("/{id}/verifyEmail")
  public Map<String, Object> verifyEmail(@PathVariable String id) {
    workflows.raiseEvent(id, NewPartyCreateAccountWorkflow.EMAIL_VERIFIED, true);
    return Map.of("id", id, "event", NewPartyCreateAccountWorkflow.EMAIL_VERIFIED);
  }
}
