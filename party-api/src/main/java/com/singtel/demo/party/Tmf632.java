package com.singtel.demo.party;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/** A deliberately small slice of the TMF632 Party Management (v5) resource model. */
public final class Tmf632 {
  private Tmf632() {}

  /** e.g. {"mediumType":"email","preferred":true,"emailAddress":"john@example.com"} */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record ContactMedium(String mediumType, Boolean preferred, String emailAddress, String phoneNumber) {}

  /** Status follows TMF632: initialized -> validated, or closed. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Individual(String id, String href, @JsonProperty("@type") String type,
                           String givenName, String familyName, String status,
                           List<ContactMedium> contactMedium, List<Map<String, Object>> partyCharacteristic) {

    public Individual withId(String newId) {
      return new Individual(newId, "/tmf-api/partyManagement/v5/individual/" + newId, "Individual",
          givenName, familyName, status, contactMedium, partyCharacteristic);
    }

    public Individual withStatus(String newStatus) {
      return new Individual(id, href, type, givenName, familyName, newStatus, contactMedium, partyCharacteristic);
    }

    /** Records the login identity created for the portal user. */
    public Individual withLoginId(String loginId) {
      return new Individual(id, href, type, givenName, familyName, status, contactMedium,
          List.of(Map.of("name", "portalLoginId", "value", loginId)));
    }

    public ContactMedium email() {
      return contactMedium.stream().filter(m -> "email".equals(m.mediumType())).findFirst()
          .orElseThrow(() -> new IllegalArgumentException("an email contactMedium is required"));
    }
  }

  /** TMF event envelope, published on topic tmf632.individual. */
  public record IndividualEvent(String eventId, String eventType, String eventTime, EventPayload event) {}

  public record EventPayload(Individual individual) {}
}
