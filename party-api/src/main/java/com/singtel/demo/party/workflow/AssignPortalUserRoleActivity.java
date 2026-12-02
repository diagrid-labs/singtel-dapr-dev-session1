package com.singtel.demo.party.workflow;

import com.singtel.demo.party.Downstream;
import io.dapr.workflows.WorkflowActivity;
import io.dapr.workflows.WorkflowActivityContext;
import org.springframework.stereotype.Component;

@Component
public class AssignPortalUserRoleActivity implements WorkflowActivity {
  private final Downstream downstream;

  public AssignPortalUserRoleActivity(Downstream downstream) {
    this.downstream = downstream;
  }

  @Override
  public Object run(WorkflowActivityContext ctx) {
    String in = ctx.getInput(String.class);
    downstream.assignRole(in, "PortalUser");
    return null;
  }
}
