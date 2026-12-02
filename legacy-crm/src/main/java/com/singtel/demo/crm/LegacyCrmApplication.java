package com.singtel.demo.crm;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * An older system that party-registry keeps in sync. It runs without a Dapr sidecar, so it
 * stands in for the services a team still calls while it migrates to Dapr.
 */
@SpringBootApplication
@RestController
public class LegacyCrmApplication {
  private static final Logger log = LoggerFactory.getLogger(LegacyCrmApplication.class);

  public static void main(String[] args) {
    SpringApplication.run(LegacyCrmApplication.class, args);
  }

  @PutMapping("/customers/{id}")
  public Map<String, String> sync(@PathVariable String id, @RequestBody Map<String, Object> customer) {
    log.info("synced customer {} to the CRM", id);
    return Map.of("crmId", "CRM-" + id);
  }
}
