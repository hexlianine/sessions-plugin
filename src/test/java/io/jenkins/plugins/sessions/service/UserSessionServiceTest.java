package io.jenkins.plugins.sessions.service;

import static org.junit.jupiter.api.Assertions.*;

import hudson.model.User;
import java.util.Collection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.jvnet.hudson.test.JenkinsRule;

public class UserSessionServiceTest {

  @RegisterExtension
  public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void testGetAllUsers() {
    UserSessionService service = UserSessionService.getInstance();
    Collection<User> users = service.getAllUsers();
    assertNotNull(users, "Users collection should not be null");
  }

  @Test
  public void testGetInstance() {
    UserSessionService service = UserSessionService.getInstance();
    assertNotNull(service, "UserSessionService should be available as extension");
  }

  @Test
  public void testGetSecurityContext() {
    UserSessionService service = UserSessionService.getInstance();
    assertNotNull(
      service.getSecurityContext(), "Security context should be available"
    );
  }

  @Test
  public void testGetSecurityRealm() {
    UserSessionService service = UserSessionService.getInstance();
    assertNotNull(service.getSecurityRealm(), "Security realm should be available");
  }

  @Test
  public void testIsAuthenticated() {
    UserSessionService service = UserSessionService.getInstance();
    // In test context without login, user should not be authenticated
    assertFalse(
      service.isAuthenticated(), "Should not be authenticated in test context"
    );
  }
}
