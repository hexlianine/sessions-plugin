package io.jenkins.plugins.sessions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class SessionSummaryTest {

  @Test
  public void testBuilder() {
    SessionSummary summary =
      SessionSummary.builder()
        .withTotalUsers(10)
        .withRunningBuilds(5)
        .withQueuedBuilds(3)
        .withOnlineAgents(7)
        .withOfflineAgents(2)
        .build();

    assertEquals(10, summary.getTotalUsers(), "Total users should match");
    assertEquals(5, summary.getRunningBuilds(), "Running builds should match");
    assertEquals(3, summary.getQueuedBuilds(), "Queued builds should match");
    assertEquals(7, summary.getOnlineAgents(), "Online agents should match");
    assertEquals(2, summary.getOfflineAgents(), "Offline agents should match");
    assertEquals(9, summary.getTotalAgents(), "Total agents should be 9");
  }

  @Test
  public void testBuilderDefaultValues() {
    SessionSummary summary = SessionSummary.builder().build();

    assertEquals(0, summary.getTotalUsers(), "Default total users should be 0");
    assertEquals(0, summary.getRunningBuilds(), "Default running builds should be 0");
    assertEquals(0, summary.getQueuedBuilds(), "Default queued builds should be 0");
    assertEquals(0, summary.getOnlineAgents(), "Default online agents should be 0");
    assertEquals(0, summary.getOfflineAgents(), "Default offline agents should be 0");
  }

  @Test
  public void testGetTotalAgents() {
    SessionSummary summary =
      SessionSummary.builder().withOnlineAgents(4).withOfflineAgents(1).build();
    assertEquals(
      5,
      summary.getTotalAgents(),
      "Total agents should be sum of online and offline"
    );
  }

  @Test
  public void testSessionSummaryConstruction() {
    SessionSummary summary =
      SessionSummary.builder()
        .withTotalUsers(5)
        .withRunningBuilds(2)
        .withQueuedBuilds(3)
        .withOnlineAgents(4)
        .withOfflineAgents(1)
        .build();

    assertEquals(5, summary.getTotalUsers(), "Total users should match");
    assertEquals(2, summary.getRunningBuilds(), "Running builds should match");
    assertEquals(3, summary.getQueuedBuilds(), "Queued builds should match");
    assertEquals(4, summary.getOnlineAgents(), "Online agents should match");
    assertEquals(1, summary.getOfflineAgents(), "Offline agents should match");
  }

  @Test
  public void testToString() {
    SessionSummary summary =
      SessionSummary.builder()
        .withTotalUsers(5)
        .withRunningBuilds(2)
        .withQueuedBuilds(3)
        .withOnlineAgents(4)
        .withOfflineAgents(1)
        .build();
    String str = summary.toString();

    assertNotNull(str);
    assertTrue(str.contains("users=5"), "Should contain users");
    assertTrue(str.contains("runningBuilds=2"), "Should contain runningBuilds");
    assertTrue(str.contains("queuedBuilds=3"), "Should contain queuedBuilds");
    assertTrue(str.contains("onlineAgents=4"), "Should contain onlineAgents");
    assertTrue(str.contains("offlineAgents=1"), "Should contain offlineAgents");
  }
}
