package com.singtel.demo.party;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

/** Once Dapr's retries are spent (or the circuit is open), return a TMF-style error. */
@RestControllerAdvice
public class DownstreamErrors {
  @ExceptionHandler(RestClientException.class)
  public ResponseEntity<Map<String, Object>> downstreamFailed(RestClientException e) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
        "code", "503",
        "reason", "Downstream unavailable",
        "message", String.valueOf(e.getMessage())));
  }
}
