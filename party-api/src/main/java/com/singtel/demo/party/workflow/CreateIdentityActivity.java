package com.singtel.demo.party.workflow;

import com.singtel.demo.party.Downstream;
import com.singtel.demo.party.Tmf632.Individual;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import org.springframework.stereotype.Component;

@Component
public class CreateIdentityActivity implements WorkflowActivity {
  private final Downstream downstream;

  public CreateIdentityActivity(Downstream downstream) {
    this.downstream = downstream;
  }

  @Override
  public Object run(WorkflowActivityContext ctx) {
    Individual in = ctx.getInput(Individual.class);
    return downstream.createIdentity(in.id(), in.email().emailAddress());
  }
}
