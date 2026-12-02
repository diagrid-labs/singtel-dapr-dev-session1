package com.singtel.demo.party.workflow;

import com.singtel.demo.party.Downstream;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import org.springframework.stereotype.Component;

@Component
public class DeletePersonActivity implements WorkflowActivity {
  private final Downstream downstream;

  public DeletePersonActivity(Downstream downstream) {
    this.downstream = downstream;
  }

  @Override
  public Object run(WorkflowActivityContext ctx) {
    String in = ctx.getInput(String.class);
    downstream.deletePerson(in);
    return null;
  }
}
