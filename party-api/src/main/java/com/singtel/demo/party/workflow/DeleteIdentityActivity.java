package com.singtel.demo.party.workflow;

import com.singtel.demo.party.Downstream;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import org.springframework.stereotype.Component;

@Component
public class DeleteIdentityActivity implements WorkflowActivity {
  private final Downstream downstream;

  public DeleteIdentityActivity(Downstream downstream) {
    this.downstream = downstream;
  }

  @Override
  public Object run(WorkflowActivityContext ctx) {
    String in = ctx.getInput(String.class);
    downstream.deleteIdentity(in);
    return null;
  }
}
