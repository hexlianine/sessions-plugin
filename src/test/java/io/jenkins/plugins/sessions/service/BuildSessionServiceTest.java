package io.jenkins.plugins.sessions.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.model.Queue;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.jvnet.hudson.test.JenkinsRule;

public class BuildSessionServiceTest {

  @RegisterExtension
  public JenkinsRule jenkins = new JenkinsRule();

  @Test
  public void testAbortBuildByJobAndNumberNotFound() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertFalse(
      service.abortBuild("does/not/exist", 1),
      "Abort should return false for non-existent build"
    );
  }

  @Test
  public void testCancelAllQueuedBuildsWhenEmpty() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertEquals(
      0,
      service.cancelAllQueuedBuilds(),
      "No queued builds should be canceled when queue is empty"
    );
  }

  @Test
  public void testCancelQueuedBuildNotFound() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertFalse(
      service.cancelQueuedBuild(99999),
      "Cancel should return false for non-existent item"
    );
  }

  @Test
  public void testGetAllExecutors() {
    BuildSessionService service = BuildSessionService.getInstance();
    List<?> executors = service.getAllExecutors();
    assertNotNull(executors, "Executors list should not be null");
    assertTrue(executors.size() >= 1, "At least one executor should be present");
  }

  @Test
  public void testGetBusyExecutorCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertEquals(
      0, service.getBusyExecutorCount(), "No executor should be busy initially"
    );
  }

  @Test
  public void testGetExecutorCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertTrue(service.getExecutorCount() >= 1, "Executor count should be positive");
  }

  @Test
  public void testGetIdleExecutorCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertTrue(
      service.getIdleExecutorCount() >= 1,
      "At least one executor should be idle initially"
    );
  }

  @Test
  public void testGetInstance() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertNotNull(service, "BuildSessionService should be available as extension");
  }

  @Test
  public void testGetQueuedBuildCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertEquals(
      0, service.getQueuedBuildCount(), "No builds should be queued initially"
    );
  }

  @Test
  public void testGetQueuedBuilds() {
    BuildSessionService service = BuildSessionService.getInstance();
    Queue.Item[] items = service.getQueuedBuilds();
    assertNotNull(items, "Queued builds should not be null");
    assertEquals(0, items.length, "No builds should be queued initially");
  }

  @Test
  public void testGetRunningBuildCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertEquals(
      0, service.getRunningBuildCount(), "No builds should be running initially"
    );
  }

  @Test
  public void testGetRunningBuilds() {
    BuildSessionService service = BuildSessionService.getInstance();
    List<?> builds = service.getRunningBuilds();
    assertNotNull(builds, "Running builds list should not be null");
    assertEquals(0, builds.size(), "No builds should be running initially");
  }

  @Test
  public void testInterruptExecutorInvalidNumber() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertFalse(
      service.interruptExecutor("", -1),
      "Interrupt should return false for invalid executor number"
    );
  }

  @Test
  public void testInterruptExecutorNodeNotFound() {
    BuildSessionService service = BuildSessionService.getInstance();
    assertFalse(
      service.interruptExecutor("does-not-exist", 0),
      "Interrupt should return false for non-existent node"
    );
  }
}
