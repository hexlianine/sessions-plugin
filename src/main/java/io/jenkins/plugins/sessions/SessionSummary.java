package io.jenkins.plugins.sessions;

import lombok.Builder;
import lombok.Getter;

/**
 * Summary of Jenkins session statistics across all session types.
 * This is a data transfer object that aggregates statistics from different
 * services.
 */
@Getter
@Builder(builderClassName = "Builder", setterPrefix = "with")
public class SessionSummary {

  private final int offlineAgents;
  private final int onlineAgents;
  private final int queuedBuilds;
  private final int runningBuilds;
  private final int totalUsers;

  private SessionSummary(int offlineAgents, int onlineAgents, int queuedBuilds,
    int runningBuilds, int totalUsers) {
    this.offlineAgents = offlineAgents;
    this.onlineAgents = onlineAgents;
    this.queuedBuilds = queuedBuilds;
    this.runningBuilds = runningBuilds;
    this.totalUsers = totalUsers;
  }

  public int getTotalAgents() {
    return onlineAgents + offlineAgents;
  }

  @Override
  public String toString() {
    return String.format(
      "SessionSummary{users=%d, runningBuilds=%d, queuedBuilds=%d, onlineAgents=%d, offlineAgents=%d}",
      totalUsers,
      runningBuilds,
      queuedBuilds,
      onlineAgents,
      offlineAgents
    );
  }

}
