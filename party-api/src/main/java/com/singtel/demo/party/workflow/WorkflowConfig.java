package com.singtel.demo.party.workflow;

import io.dapr.spring.workflows.config.EnableDaprWorkflows;
import org.springframework.context.annotation.Configuration;

/** Registers every Workflow / WorkflowActivity bean with the Dapr workflow runtime. */
@Configuration
@EnableDaprWorkflows
public class WorkflowConfig {}
