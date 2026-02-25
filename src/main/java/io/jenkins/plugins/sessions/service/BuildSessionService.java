package io.jenkins.plugins.sessions.service;

import hudson.Extension;
import hudson.model.Computer;
import hudson.model.Executor;
import hudson.model.Job;
import hudson.model.Node;
import hudson.model.Queue;
import hudson.model.Run;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import jenkins.model.Jenkins;

/**
 * Service for managing build sessions - running builds, queue, and executor
 * management. Follows Single Responsibility Principle - handles only build
 * execution concerns.
 */
@Extension
public class BuildSessionService {

  private static final Logger LOGGER =
    Logger.getLogger(BuildSessionService.class.getName());

  /**
   * Gets the singleton instance of this service.
   *
   * @return the BuildSessionService instance, or null if Jenkins is unavailable
   */
  public static BuildSessionService getInstance() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins != null) {
      return jenkins.getExtensionList(BuildSessionService.class).get(0);
    }
    return null;
  }

  /**
   * Aborts a running build.
   *
   * @param build
   *          the build to abort
   */
  public void abortBuild(Run<?, ?> build) {
    Executor executor = build.getExecutor();
    if (executor != null) {
      executor.interrupt();
      LOGGER.log(Level.INFO, "Aborted build: {0}", build.getFullDisplayName());
    }
  }

  /**
   * Aborts a running build by job full name and build number.
   *
   * @param jobFullName
   *          the Jenkins job full name
   * @param buildNumber
   *          the build number
   * @return true if the build was found and abort was requested
   */
  public boolean abortBuild(String jobFullName, int buildNumber) {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null || jobFullName == null || jobFullName.isEmpty()) {
      return false;
    }
    Job<?, ?> job = jenkins.getItemByFullName(jobFullName, Job.class);
    if (job == null) {
      return false;
    }
    Run<?, ?> build = job.getBuildByNumber(buildNumber);
    if (build == null) {
      return false;
    }
    abortBuild(build);
    return true;
  }

  /**
   * Cancels all queued build items.
   *
   * @return number of items successfully canceled
   */
  public int cancelAllQueuedBuilds() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return 0;
    }
    int canceledCount = 0;
    for (Queue.Item item : jenkins.getQueue().getItems()) {
      if (jenkins.getQueue().cancel(item)) {
        canceledCount++;
      }
    }
    return canceledCount;
  }

  /**
   * Cancels a queued build item.
   *
   * @param itemId
   *          the queue item ID
   * @return true if cancelled successfully
   */
  public boolean cancelQueuedBuild(long itemId) {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return false;
    }
    Queue.Item item = jenkins.getQueue().getItem(itemId);
    if (item != null) {
      return jenkins.getQueue().cancel(item);
    }
    return false;
  }

  /**
   * Gets all executors from all computers, including one-off executors.
   *
   * @return list of all executors
   */
  public List<Executor> getAllExecutors() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return Collections.emptyList();
    }

    List<Executor> executors = new ArrayList<>();
    for (Computer computer : jenkins.getComputers()) {
      executors.addAll(computer.getExecutors());
      executors.addAll(computer.getOneOffExecutors());
    }
    return executors;
  }

  /**
   * Gets the count of busy executors.
   *
   * @return number of busy executors
   */
  public int getBusyExecutorCount() {
    int busyCount = 0;
    for (Executor executor : getAllExecutors()) {
      if (executor.isBusy()) {
        busyCount++;
      }
    }
    return busyCount;
  }

  /**
   * Gets the count of all executors (including one-off executors).
   *
   * @return total executor count
   */
  public int getExecutorCount() {
    return getAllExecutors().size();
  }

  /**
   * Gets the count of idle executors.
   *
   * @return number of idle executors
   */
  public int getIdleExecutorCount() {
    int idleCount = 0;
    for (Executor executor : getAllExecutors()) {
      if (!executor.isBusy()) {
        idleCount++;
      }
    }
    return idleCount;
  }

  /**
   * Gets the count of builds waiting in queue.
   *
   * @return number of queued builds
   */
  public int getQueuedBuildCount() {
    return getQueuedBuilds().length;
  }

  /**
   * Gets all items currently in the build queue.
   *
   * @return array of queued items
   */
  public Queue.Item[] getQueuedBuilds() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return new Queue.Item[0];
    }
    return jenkins.getQueue().getItems();
  }

  /**
   * Gets the count of currently running builds.
   *
   * @return number of running builds
   */
  public int getRunningBuildCount() {
    return getRunningBuilds().size();
  }

  /**
   * Gets all currently running builds.
   *
   * @return list of running builds
   */
  public List<Run<?, ?>> getRunningBuilds() {
    List<Run<?, ?>> runningBuilds = new ArrayList<>();
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null) {
      return runningBuilds;
    }

    for (Computer computer : jenkins.getComputers()) {
      for (Executor executor : computer.getExecutors()) {
        Run<?, ?> build = getBuildFromExecutor(executor);
        if (build != null) {
          runningBuilds.add(build);
        }
      }
      for (Executor executor : computer.getOneOffExecutors()) {
        Run<?, ?> build = getBuildFromExecutor(executor);
        if (build != null) {
          runningBuilds.add(build);
        }
      }
    }
    return runningBuilds;
  }

  /**
   * Interrupts a specific executor on a node/computer.
   *
   * @param nodeName
   *          the node name (or empty/null for controller)
   * @param executorNumber
   *          the executor number
   * @return true if executor was found and interrupt was requested
   */
  public boolean interruptExecutor(String nodeName, int executorNumber) {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null || executorNumber < 0) {
      return false;
    }

    Node node =
      (nodeName == null || nodeName.isEmpty())
        ? jenkins
        : jenkins.getNode(nodeName);
    if (node == null) {
      return false;
    }

    Computer computer = node.toComputer();
    if (computer == null) {
      return false;
    }
    Executor executor = findExecutorByNumber(computer, executorNumber);
    if (executor == null) {
      return false;
    }

    executor.interrupt();
    LOGGER.log(
      Level.INFO,
      "Interrupted executor {0} on node {1}",
      new Object[] {
        executorNumber,
        node.getNodeName().isEmpty() ? "controller" : node.getNodeName(),
      }
    );
    return true;
  }

  private Executor findExecutorByNumber(Computer computer, int executorNumber) {
    for (Executor executor : computer.getExecutors()) {
      if (executor != null && executor.getNumber() == executorNumber) {
        return executor;
      }
    }
    for (Executor executor : computer.getOneOffExecutors()) {
      if (executor != null && executor.getNumber() == executorNumber) {
        return executor;
      }
    }
    return null;
  }

  private Run<?, ?> getBuildFromExecutor(Executor executor) {
    if (executor.isBusy()) {
      Queue.Executable executable = executor.getCurrentExecutable();
      if (executable instanceof Run) {
        return (Run<?, ?>) executable;
      }
    }
    return null;
  }
}
