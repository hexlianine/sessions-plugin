package io.jenkins.plugins.sessions.service;

import hudson.Extension;
import hudson.model.Computer;
import hudson.model.Node;
import hudson.model.User;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import jenkins.model.Jenkins;

/**
 * Service for managing agent sessions - node/agent connection management.
 * Follows Single Responsibility Principle - handles only agent connectivity
 * concerns.
 */
@Extension
public class AgentSessionService {

  private static final Logger LOGGER =
    Logger.getLogger(AgentSessionService.class.getName());

  /**
   * Gets the singleton instance of this service.
   *
   * @return the AgentSessionService instance, or null if Jenkins is unavailable
   */
  public static AgentSessionService getInstance() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins != null) {
      return jenkins.getExtensionList(AgentSessionService.class).get(0);
    }
    return null;
  }

  /**
   * Disconnects an agent.
   *
   * @param nodeName
   *          the node name
   * @param reason
   *          the disconnect reason
   * @return true if disconnect was initiated
   */
  public boolean disconnectAgent(String nodeName, String reason) {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return false;
    }
    Node node = jenkins.getNode(nodeName);
    if (node != null) {
      Computer computer = node.toComputer();
      if (computer != null) {
        computer.disconnect(
          new hudson.slaves.OfflineCause.UserCause(
            User.current(), reason
          )
        );
        LOGGER.log(
          Level.INFO, "Disconnected agent: {0}, reason: {1}",
          new Object[] {nodeName, reason}
        );
        return true;
      }
    }
    return false;
  }

  /**
   * Gets all configured nodes/agents.
   *
   * @return list of all nodes
   */
  public List<Node> getAllAgents() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return Collections.emptyList();
    }
    return jenkins.getNodes();
  }

  /**
   * Gets all computers (controller + agents).
   *
   * @return array of all computers
   */
  public Computer[] getAllComputers() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return new Computer[0];
    }
    return jenkins.getComputers();
  }

  /**
   * Gets all offline agents.
   *
   * @return list of offline nodes
   */
  public List<Node> getOfflineAgents() {
    List<Node> offlineAgents = new ArrayList<>();
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return offlineAgents;
    }

    for (Node node : jenkins.getNodes()) {
      Computer computer = node.toComputer();
      if (computer == null || computer.isOffline()) {
        offlineAgents.add(node);
      }
    }
    return offlineAgents;
  }

  /**
   * Gets all online agents.
   *
   * @return list of online nodes
   */
  public List<Node> getOnlineAgents() {
    List<Node> onlineAgents = new ArrayList<>();
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return onlineAgents;
    }

    for (Node node : jenkins.getNodes()) {
      Computer computer = node.toComputer();
      if (computer != null && computer.isOnline()) {
        onlineAgents.add(node);
      }
    }
    return onlineAgents;
  }

  /**
   * Gets the agent connection status.
   *
   * @param nodeName
   *          the node name
   * @return true if online, false otherwise
   */
  public boolean isAgentOnline(String nodeName) {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return false;
    }
    Node node = jenkins.getNode(nodeName);
    if (node != null) {
      Computer computer = node.toComputer();
      return computer != null && computer.isOnline();
    }
    return false;
  }

  /**
   * Reconnects an agent.
   *
   * @param nodeName
   *          the node name
   * @return true if reconnect was initiated
   */
  public boolean reconnectAgent(String nodeName) {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return false;
    }
    Node node = jenkins.getNode(nodeName);
    if (node != null) {
      Computer computer = node.toComputer();
      if (computer != null) {
        computer.connect(true);
        LOGGER.log(Level.INFO, "Reconnecting agent: {0}", nodeName);
        return true;
      }
    }
    return false;
  }
}
