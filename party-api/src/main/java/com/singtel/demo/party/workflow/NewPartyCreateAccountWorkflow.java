package com.singtel.demo.party.workflow;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.singtel.demo.party.Tmf632.Individual;
import io.dapr.durabletask.TaskCanceledException;
import io.dapr.workflows.Workflow;
import io.dapr.workflows.WorkflowStub;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * TMF632 "New Party Create Account" as a durable workflow:
 *
 * <ol>
 *   <li>create the Person in party-registry</li>
 *   <li>add the email contact medium</li>
 *   <li>assign the PortalUser role</li>
 *   <li>create the login identity in identity-api (behind Apigee)</li>
 *   <li>publish IndividualCreateEvent (status initialized); notification emails a link</li>
 *   <li>wait for the customer to verify, for hours or days if needed</li>
 *   <li>verified: status validated. Not verified in time: undo steps 1-4, status closed.</li>
 * </ol>
 *
 * Every step is checkpointed, so a pod restart picks up where it left off.
 */
@Component
public class NewPartyCreateAccountWorkflow implements Workflow {
  public static final String EMAIL_VERIFIED = "EmailVerified";

  public record Input(Individual individual, long verifyWithinSeconds) {
    private static final ObjectMapper JSON = new ObjectMapper();

    // `dapr workflow run -x '{...}'` passes the input as a JSON string rather than an object.
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    static Input fromCli(String json) throws JsonProcessingException {
      return JSON.readValue(json, Input.class);
    }
  }

  @Override
  public WorkflowStub create() {
    return ctx -> {
      Input input = ctx.getInput(Input.class);
      Individual party = input.individual();

      ctx.setCustomStatus("creating person");
      ctx.callActivity(CreatePersonActivity.class.getName(), party).await();

      ctx.setCustomStatus("adding contact medium");
      ctx.callActivity(AddContactMediumActivity.class.getName(), party).await();

      ctx.setCustomStatus("assigning PortalUser role");
      ctx.callActivity(AssignPortalUserRoleActivity.class.getName(), party.id()).await();

      ctx.setCustomStatus("creating login identity");
      String loginId = ctx.callActivity(CreateIdentityActivity.class.getName(), party, String.class).await();
      Individual created = party.withLoginId(loginId);

      ctx.callActivity(PublishEventActivity.class.getName(),
          new PublishEventActivity.Request("IndividualCreateEvent", created)).await();

      ctx.setCustomStatus("waiting for email verification");
      try {
        ctx.waitForExternalEvent(EMAIL_VERIFIED, Duration.ofSeconds(input.verifyWithinSeconds()), Boolean.class).await();
      } catch (TaskCanceledException notVerifiedInTime) {
        ctx.setCustomStatus("not verified, rolling back");
        ctx.callActivity(DeleteIdentityActivity.class.getName(), loginId).await();
        ctx.callActivity(DeletePersonActivity.class.getName(), party.id()).await();
        Individual closed = created.withStatus("closed");
        ctx.callActivity(PublishEventActivity.class.getName(),
            new PublishEventActivity.Request("IndividualStateChangeEvent", closed)).await();
        ctx.setCustomStatus("closed");
        ctx.complete(closed);
        return;
      }

      Individual validated = created.withStatus("validated");
      ctx.callActivity(PublishEventActivity.class.getName(),
          new PublishEventActivity.Request("IndividualStateChangeEvent", validated)).await();
      ctx.setCustomStatus("validated");
      ctx.complete(validated);
    };
  }
}
