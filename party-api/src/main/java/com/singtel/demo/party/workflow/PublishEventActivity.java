package com.singtel.demo.party.workflow;

import com.singtel.demo.party.PartyEvents;
import com.singtel.demo.party.Tmf632.Individual;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import org.springframework.stereotype.Component;

@Component
public class PublishEventActivity implements WorkflowActivity {
  public record Request(String eventType, Individual individual) {}

  private final PartyEvents events;

  public PublishEventActivity(PartyEvents events) {
    this.events = events;
  }

  @Override
  public Object run(WorkflowActivityContext ctx) {
    Request r = ctx.getInput(Request.class);
    events.publish(r.eventType(), r.individual());
    return null;
  }
}
