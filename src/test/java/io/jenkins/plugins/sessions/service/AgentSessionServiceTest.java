package io.jenkins.plugins.sessions.service;

import static org.junit.jupiter.api.Assertions.*;

import hudson.model.Computer;
import hudson.model.Node;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.jvnet.hudson.test.JenkinsRule;

public class AgentSessionServiceTest {

  @RegisterExtension
  public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void testDisconnectAgentNotFound() {
    AgentSessionService service = AgentSessionService.getInstance();
    assertFalse(
      service.disconnectAgent("non-existent-agent", "test"),
      "Disconnect should return false for non-existent agent"
    );
  }

  @Test
  public void testGetAllAgents() {
    AgentSessionService service = AgentSessionService.getInstance();
    List<Node> agents = service.getAllAgents();
    assertNotNull(agents, "Agents list should not be null");
    // By default, JenkinsRule has no agents configured
  }

  @Test
  public void testGetAllComputers() {
    AgentSessionService service = AgentSessionService.getInstance();
    Computer[] computers = service.getAllComputers();
    assertNotNull(computers, "Computers array should not be null");
    assertTrue(computers.length >= 1, "At least master computer should exist");
  }

  @Test
  public void testGetInstance() {
    AgentSessionService service = AgentSessionService.getInstance();
    assertNotNull(service, "AgentSessionService should be available as extension");
  }

  @Test
  public void testGetOfflineAgents() {
    AgentSessionService service = AgentSessionService.getInstance();
    List<Node> offlineAgents = service.getOfflineAgents();
    assertNotNull(offlineAgents, "Offline agents list should not be null");
  }

  @Test
  public void testGetOnlineAgents() {
    AgentSessionService service = AgentSessionService.getInstance();
    List<Node> onlineAgents = service.getOnlineAgents();
    assertNotNull(onlineAgents, "Online agents list should not be null");
  }

  @Test
  public void testIsAgentOnlineNotFound() {
    AgentSessionService service = AgentSessionService.getInstance();
    assertFalse(
      service.isAgentOnline("non-existent-agent"),
      "Non-existent agent should return false"
    );
  }

  @Test
  public void testReconnectAgentNotFound() {
    AgentSessionService service = AgentSessionService.getInstance();
    assertFalse(
      service.reconnectAgent("non-existent-agent"),
      "Reconnect should return false for non-existent agent"
    );
  }
}
