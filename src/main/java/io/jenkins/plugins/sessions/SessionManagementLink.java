package io.jenkins.plugins.sessions;

import hudson.Extension;
import hudson.model.Executor;
import hudson.model.ManagementLink;
import hudson.model.Queue;
import hudson.model.Run;
import hudson.model.User;
import io.jenkins.plugins.sessions.service.AgentSessionService;
import io.jenkins.plugins.sessions.service.ApiTokenService;
import io.jenkins.plugins.sessions.service.BuildSessionService;
import io.jenkins.plugins.sessions.service.UserSessionService;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import jenkins.model.Jenkins;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.StaplerResponse2;
import org.kohsuke.stapler.interceptor.RequirePOST;

/**
 * Management link exposing information about active HTTP user sessions.
 *
 * <p>
 * This action is intended for Jenkins administrators and provides a simple UI
 * to inspect currently active user sessions backed by
 * {@link UserSessionService}.
 * </p>
 */
@Extension
public class SessionManagementLink extends ManagementLink {

  private static final DateTimeFormatter LOCAL_DATE_TIME_FORMATTER =
    DateTimeFormatter.ofPattern(
      "yyyy-MM-dd HH:mm:ss"
    );

  @RequirePOST
  public void doAbortBuild(StaplerRequest2 req, StaplerResponse2 rsp)
    throws IOException {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);

    String jobFullName = req.getParameter("jobFullName");
    String buildNumber = req.getParameter("buildNumber");
    if (
      jobFullName != null
        && !jobFullName.isEmpty()
        && buildNumber != null
        && !buildNumber.isEmpty()
    ) {
      BuildSessionService service = BuildSessionService.getInstance();
      if (service != null) {
        try {
          service.abortBuild(jobFullName, Integer.parseInt(buildNumber));
        } catch (NumberFormatException ignored) {
          // Ignore invalid build numbers from malformed requests.
        }
      }
    }
    rsp.sendRedirect2(getManagementContextPath() + "/build");
  }

  @RequirePOST
  public void doCancelAllQueuedBuilds(StaplerRequest2 req, StaplerResponse2 rsp)
    throws IOException {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);

    BuildSessionService service = BuildSessionService.getInstance();
    if (service != null) {
      service.cancelAllQueuedBuilds();
    }
    rsp.sendRedirect2(getManagementContextPath() + "/build");
  }

  @RequirePOST
  public void doCancelQueuedBuild(StaplerRequest2 req, StaplerResponse2 rsp)
    throws IOException {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);

    String itemId = req.getParameter("itemId");
    if (itemId != null && !itemId.isEmpty()) {
      BuildSessionService service = BuildSessionService.getInstance();
      if (service != null) {
        try {
          service.cancelQueuedBuild(Long.parseLong(itemId));
        } catch (NumberFormatException ignored) {
          // Ignore invalid IDs from malformed requests.
        }
      }
    }
    rsp.sendRedirect2(getManagementContextPath() + "/build");
  }

  @RequirePOST
  public void doInterruptExecutor(StaplerRequest2 req, StaplerResponse2 rsp)
    throws IOException {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);

    String nodeName = req.getParameter("nodeName");
    String executorNumber = req.getParameter("executorNumber");
    if (executorNumber != null && !executorNumber.isEmpty()) {
      BuildSessionService service = BuildSessionService.getInstance();
      if (service != null) {
        try {
          service.interruptExecutor(nodeName, Integer.parseInt(executorNumber));
        } catch (NumberFormatException ignored) {
          // Ignore invalid executor numbers from malformed requests.
        }
      }
    }
    rsp.sendRedirect2(getManagementContextPath() + "/build");
  }

  /**
   * Action method to invalidate a specific user's sessions.
   *
   * This can be invoked from the UI with a POST form specifying a user ID.
   */
  @RequirePOST
  public void doInvalidateUser(StaplerRequest2 req, StaplerResponse2 rsp)
    throws IOException, ServletException {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);

    String userId = req.getParameter("userId");
    if (userId != null && !userId.isEmpty()) {
      UserSessionService service = UserSessionService.getInstance();
      if (service != null) {
        service.invalidateSession(userId);
      }
    }
    rsp.sendRedirect2(".");
  }

  /**
   * Formats an instant to local server time as yyyy-MM-dd HH:mm:ss.
   */
  public String formatLocalDateTime(Instant timestamp) {
    if (timestamp == null) {
      return "";
    }
    return LOCAL_DATE_TIME_FORMATTER.format(
      timestamp.atZone(ZoneId.systemDefault()).toLocalDateTime()
    );
  }

  /**
   * Returns the number of active HTTP sessions (may be greater than the
   * number of unique users).
   */
  public int getActiveHttpSessionCount() {
    UserSessionService service = UserSessionService.getInstance();
    if (service == null) {
      return 0;
    }
    return service.getActiveHttpSessionCount();
  }

  /**
   * Returns snapshots of active HTTP sessions for display purposes.
   */
  public List<UserSessionService.HttpSessionSnapshot> getActiveHttpSessionSnapshots() {
    UserSessionService service = UserSessionService.getInstance();
    if (service == null) {
      return Collections.emptyList();
    }
    return service.getActiveHttpSessionSnapshots();
  }

  /**
   * Returns the number of active user sessions.
   */
  public int getActiveSessionCount() {
    UserSessionService service = UserSessionService.getInstance();
    if (service == null) {
      return 0;
    }
    return service.getActiveSessionCount();
  }

  /**
   * Returns all user IDs that currently have an active session.
   */
  public Set<String> getActiveUsers() {
    UserSessionService service = UserSessionService.getInstance();
    if (service == null) {
      return Collections.emptySet();
    }
    return service.getAllActiveSessionUserIds();
  }

  public List<ApiTokenSessionInfo> getActiveUsersWithApiTokens() {
    ApiTokenService service = ApiTokenService.getInstance();
    if (service == null) {
      return Collections.emptyList();
    }
    return getActiveUsers().stream()
      .sorted()
      .map(
        userId -> new ApiTokenSessionInfo(service.getApiTokenCount(userId), userId)
      )
      .filter(info -> info.getTokenCount() > 0)
      .toList();
  }

  public int getBusyExecutorCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    if (service == null) {
      return 0;
    }
    return service.getBusyExecutorCount();
  }

  @Override
  public Category getCategory() {
    return Category.SECURITY;
  }

  /**
   * Convenience method for the Jelly view to get the current user.
   */
  public User getCurrentUser() {
    return User.current();
  }

  @Override
  public String getDescription() {
    return "Monitor active user sessions, HTTP sessions, builds, and agents.";
  }

  @Override
  public String getDisplayName() {
    return "Sessions";
  }

  public int getExecutorCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    if (service == null) {
      return 0;
    }
    return service.getExecutorCount();
  }

  public List<ExecutorInfo> getExecutors() {
    BuildSessionService service = BuildSessionService.getInstance();
    if (service == null) {
      return Collections.emptyList();
    }
    return service.getAllExecutors().stream().map(this::toExecutorInfo).toList();
  }

  /**
   * Only show the action to administrators.
   */
  @Override
  public String getIconFileName() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins == null || !jenkins.hasPermission(Jenkins.ADMINISTER)) {
      return null;
    }
    return "symbol-cube";
  }

  public int getIdleExecutorCount() {
    BuildSessionService service = BuildSessionService.getInstance();
    if (service == null) {
      return 0;
    }
    return service.getIdleExecutorCount();
  }

  public String getManagementContextPath() {
    return Jenkins.get().getServletContext().getContextPath()
      + "/manage/" + getUrlName();
  }

  public List<QueuedBuildInfo> getQueuedBuildItems() {
    BuildSessionService service = BuildSessionService.getInstance();
    if (service == null) {
      return Collections.emptyList();
    }
    return Arrays.stream(service.getQueuedBuilds())
      .map(this::toQueuedBuildInfo)
      .toList();
  }

  public List<RunningBuildInfo> getRunningBuildItems() {
    BuildSessionService service = BuildSessionService.getInstance();
    if (service == null) {
      return Collections.emptyList();
    }
    return service.getRunningBuilds().stream().map(this::toRunningBuildInfo).toList();
  }

  public SessionSummary getSessionSummary() {
    UserSessionService userSessionService = UserSessionService.getInstance();
    BuildSessionService buildSessionService = BuildSessionService.getInstance();
    AgentSessionService agentSessionService = AgentSessionService.getInstance();

    return SessionSummary.builder()
      .withTotalUsers(
        userSessionService != null
          ? userSessionService.getActiveSessionCount()
          : 0
      )
      .withRunningBuilds(
        buildSessionService != null
          ? buildSessionService.getRunningBuildCount()
          : 0
      )
      .withQueuedBuilds(
        buildSessionService != null
          ? buildSessionService.getQueuedBuildCount()
          : 0
      )
      .withOnlineAgents(
        agentSessionService != null
          ? agentSessionService.getOnlineAgents().size()
          : 0
      )
      .withOfflineAgents(
        agentSessionService != null
          ? agentSessionService.getOfflineAgents().size()
          : 0
      )
      .build();
  }

  /**
   * Returns the configured session timeout (in seconds).
   */
  public long getSessionTimeoutSeconds() {
    UserSessionService service = UserSessionService.getInstance();
    if (service == null) {
      return 0L;
    }
    return service.getSessionTimeoutSeconds();
  }

  @Override
  public String getUrlName() {
    return "sessions";
  }

  /**
   * Resolves display user name for a user id. Falls back to user id.
   */
  public String retrieveUserName(String userId) {
    if (userId == null || userId.isEmpty()) {
      return "";
    }
    User user = User.getById(userId, false);
    if (user == null) {
      return userId;
    }
    String displayName = user.getDisplayName();
    return displayName != null && !displayName.isEmpty() ? displayName : userId;
  }

  private ExecutorInfo toExecutorInfo(Executor executor) {
    String nodeName = "controller";
    if (
      executor.getOwner() != null
        && executor.getOwner().getName() != null
        && !executor.getOwner().getName().isEmpty()
    ) {
      nodeName = executor.getOwner().getName();
    }

    String currentExecutable = "";
    if (executor.getCurrentExecutable() != null) {
      currentExecutable = executor.getCurrentExecutable().toString();
    }

    return new ExecutorInfo(
      currentExecutable,
      executor.isBusy(),
      nodeName,
      executor.getNumber()
    );
  }

  private QueuedBuildInfo toQueuedBuildInfo(Queue.Item item) {
    return new QueuedBuildInfo(item.getId(), item.task.getFullDisplayName());
  }

  private RunningBuildInfo toRunningBuildInfo(Run<?, ?> build) {
    return new RunningBuildInfo(
      build.getNumber(),
      build.getParent().getFullName(),
      build.getFullDisplayName()
    );
  }

  @Getter
  @RequiredArgsConstructor
  public static class ApiTokenSessionInfo {

    private final int tokenCount;
    private final String userId;
  }

  @Getter
  public static class ExecutorInfo {

    private final boolean busy;
    private final String currentExecutable;
    private final int executorNumber;
    private final String nodeName;

    ExecutorInfo(
      String currentExecutable,
      boolean busy,
      String nodeName,
      int executorNumber) {
      this.currentExecutable = currentExecutable;
      this.busy = busy;
      this.nodeName = nodeName;
      this.executorNumber = executorNumber;
    }
  }

  @Getter
  public static class QueuedBuildInfo {

    private final String fullDisplayName;
    private final long id;

    QueuedBuildInfo(long id, String fullDisplayName) {
      this.id = id;
      this.fullDisplayName = fullDisplayName;
    }
  }

  @Getter
  public static class RunningBuildInfo {

    private final String fullDisplayName;
    private final String jobFullName;
    private final int number;

    RunningBuildInfo(int number, String jobFullName, String fullDisplayName) {
      this.number = number;
      this.jobFullName = jobFullName;
      this.fullDisplayName = fullDisplayName;
    }
  }
}
