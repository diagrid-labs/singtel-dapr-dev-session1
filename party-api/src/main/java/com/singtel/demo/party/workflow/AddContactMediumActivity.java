package com.singtel.demo.party.workflow;

import com.singtel.demo.party.Downstream;
import com.singtel.demo.party.Tmf632.Individual;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import org.springframework.stereotype.Component;

@Component
public class AddContactMediumActivity implements WorkflowActivity {
  private final Downstream downstream;

  public AddContactMediumActivity(Downstream downstream) {
    this.downstream = downstream;
  }

  @Override
  public Object run(WorkflowActivityContext ctx) {
    Individual in = ctx.getInput(Individual.class);
    downstream.addContactMedium(in.id(), in.email());
    return null;
  }
}
