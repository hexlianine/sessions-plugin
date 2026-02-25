package io.jenkins.plugins.sessions.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.jvnet.hudson.test.JenkinsRule;

public class ApiTokenServiceTest {

  @RegisterExtension
  public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void testGetApiTokenCountNoUser() {
    ApiTokenService service = ApiTokenService.getInstance();
    assertEquals(
      0,
      service.getApiTokenCount("non-existent-user"),
      "Non-existent user should have 0 API tokens"
    );
  }

  @Test
  public void testGetInstance() {
    ApiTokenService service = ApiTokenService.getInstance();
    assertNotNull(service, "ApiTokenService should be available as extension");
  }

  @Test
  public void testHasApiTokenNoUser() {
    ApiTokenService service = ApiTokenService.getInstance();
    assertFalse(
      service.hasApiToken("non-existent-user"),
      "Non-existent user should have no API tokens"
    );
  }
}
