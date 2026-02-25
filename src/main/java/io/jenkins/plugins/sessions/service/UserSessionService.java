package io.jenkins.plugins.sessions.service;

import hudson.Extension;
import hudson.init.InitMilestone;
import hudson.init.Initializer;
import hudson.init.Terminator;
import hudson.model.User;
import hudson.security.SecurityRealm;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import jenkins.model.Jenkins;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.java.Log;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Service for managing HTTP user sessions and authentication.
 * Follows Single Responsibility Principle - handles only user session concerns.
 *
 * <p>
 * This service tracks active user sessions across the Jenkins instance.
 * Sessions must be registered via {@link #registerSession(String)} and
 * can be invalidated via {@link #invalidateSession(String)}.
 * </p>
 *
 * <p>
 * <b>Important Notes:</b>
 * <ul>
 * <li>Sessions are stored in-memory and will be lost on Jenkins restart</li>
 * <li>Idle sessions are automatically cleaned up by a background thread</li>
 * <li>Expired sessions (older than sessionTimeoutSeconds) are removed
 * automatically</li>
 * </ul>
 * </p>
 */
@Log
@Extension
public class UserSessionService {

  /**
   * Background cleanup interval in minutes (5 minutes).
   * This ensures idle sessions are cleaned up even without HTTP requests.
   */
  private static final int CLEANUP_INTERVAL_MINUTES = 5;

  /**
   * Default session timeout in seconds (30 minutes).
   */
  private static final int DEFAULT_SESSION_TIMEOUT_SECONDS = 30 * 60;

  /**
   * Gets the singleton instance of this service.
   *
   * @return the UserSessionService instance, or null if Jenkins is unavailable
   */
  public static UserSessionService getInstance() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins != null) {
      return jenkins.getExtensionList(UserSessionService.class).get(0);
    }
    return null;
  }

  /**
   * Initializes the service on Jenkins startup.
   * Cleans up any stale sessions and starts background cleanup thread.
   */
  @Initializer(after = InitMilestone.PLUGINS_STARTED)
  public static void initialize() {
    UserSessionService service = getInstance();
    if (service != null) {
      // Clean up any stale sessions on startup (sessions are in-memory, so this
      // will be empty after restart, but ensures clean state)
      service.cleanupExpiredSessions();
      log.info(
        "UserSessionService initialized. Sessions are in-memory and will be lost on restart."
      );

      // Start background cleanup thread for idle sessions
      service.startBackgroundCleanup();
    }
  }

  /**
   * Shuts down background threads on Jenkins shutdown.
   */
  @Terminator
  public static void shutdown() {
    UserSessionService service = getInstance();
    if (service != null) {
      service.stopBackgroundCleanup();
    }
  }

  /**
   * Map of HTTP session IDs to their session information.
   * This tracks real HttpSession objects for monitoring purposes.
   */
  private final ConcurrentHashMap<String, SessionInfo> activeHttpSessions =
    new ConcurrentHashMap<>();

  /**
   * Map of user IDs to their session information (last activity timestamp).
   * Thread-safe for concurrent access.
   * Note: This is in-memory only and will be lost on Jenkins restart.
   */
  private final ConcurrentHashMap<String, Instant> activeSessions =
    new ConcurrentHashMap<>();

  /**
   * Scheduled executor service for background cleanup of expired sessions.
   * Ensures idle sessions are cleaned up even when no HTTP requests occur.
   */
  private ScheduledExecutorService cleanupExecutor;

  /**
   * Session timeout in seconds. Sessions older than this are considered inactive.
   */
  @Getter
  private long sessionTimeoutSeconds = DEFAULT_SESSION_TIMEOUT_SECONDS;

  /**
   * Removes expired sessions from the active sessions map.
   * This method is called automatically by:
   * <ul>
   * <li>The HTTP filter on every request</li>
   * <li>A background thread periodically (every 5 minutes)</li>
   * <li>When refreshing sessions</li>
   * </ul>
   * This ensures idle sessions are cleaned up even when no HTTP requests occur.
   */
  public void cleanupExpiredSessions() {
    if (activeSessions.isEmpty() && activeHttpSessions.isEmpty()) {
      return; // Nothing to clean
    }

    Instant expirationThreshold = Instant.now().minusSeconds(sessionTimeoutSeconds);
    int beforeSize = activeSessions.size();
    int beforeHttpSize = activeHttpSessions.size();
    activeSessions.entrySet()
      .removeIf(entry -> entry.getValue().isBefore(expirationThreshold));
    activeHttpSessions.entrySet()
      .removeIf(
        entry -> entry.getValue().isInvalidated()
          || entry.getValue().lastActivity.isBefore(expirationThreshold)
      );
    int afterSize = activeSessions.size();
    int afterHttpSize = activeHttpSessions.size();
    int removed = beforeSize - afterSize;
    int removedHttp = beforeHttpSize - afterHttpSize;

    if (
      (removed > 0 || removedHttp > 0)
        && log.isLoggable(java.util.logging.Level.FINE)
    ) {
      log.fine(
        String.format(
          "Cleaned up %d expired user session(s) and %d expired HTTP session(s). Remaining users: %d, HTTP sessions: %d",
          removed,
          removedHttp,
          afterSize,
          afterHttpSize
        )
      );
    }
  }

  /**
   * Filters a list of user IDs to return only those with an active session.
   * Requires administrator permission.
   *
   * @param userIds
   *          the list of user IDs to check
   * @return list of user IDs with an active session
   * @throws AccessDeniedException
   *           if the caller lacks admin permission
   */
  public List<String> filterActiveSessionUsers(List<String> userIds) {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    if (userIds == null || userIds.isEmpty()) {
      return Collections.emptyList();
    }
    return userIds.stream()
      .filter(this::hasActiveSessionInternal)
      .toList();
  }

  /**
   * Returns the count of active HTTP sessions (not users).
   * Requires administrator permission.
   */
  public int getActiveHttpSessionCount() {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    cleanupExpiredSessions();
    return activeHttpSessions.size();
  }

  /**
   * Gets all active HTTP session IDs.
   * Requires administrator permission.
   *
   * @return set of active HTTP session IDs
   */
  public Set<String> getActiveHttpSessionIds() {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    cleanupExpiredSessions();
    return Collections.unmodifiableSet(activeHttpSessions.keySet());
  }

  // ==================== Session Registration ====================

  /**
   * Gets snapshots of active HTTP sessions for monitoring.
   * Requires administrator permission.
   *
   * @return list of active HTTP session snapshots
   */
  public List<HttpSessionSnapshot> getActiveHttpSessionSnapshots() {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    cleanupExpiredSessions();
    if (activeHttpSessions.isEmpty()) {
      return Collections.emptyList();
    }
    List<HttpSessionSnapshot> snapshots = new ArrayList<>();
    for (SessionInfo info : activeHttpSessions.values()) {
      snapshots.add(
        new HttpSessionSnapshot(
          info.createdAt,
          info.lastActivity,
          info.sessionId,
          info.userId
        )
      );
    }
    return snapshots;
  }

  /**
   * Gets the count of active sessions.
   * Requires administrator permission.
   *
   * @return number of active sessions
   */
  public int getActiveSessionCount() {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    cleanupExpiredSessions();
    if (activeHttpSessions.isEmpty()) {
      return activeSessions.size();
    }
    Set<String> users = new HashSet<>(activeSessions.keySet());
    for (SessionInfo info : activeHttpSessions.values()) {
      users.add(info.userId);
    }
    return users.size();
  }

  /**
   * Checks the active session status for a list of user IDs.
   * Returns a map where each user ID maps to whether they have an active session.
   * Requires administrator permission.
   *
   * @param userIds
   *          the list of user IDs to check
   * @return map of user ID to active session status (true if active, false
   *         otherwise)
   * @throws AccessDeniedException
   *           if the caller lacks admin permission
   */
  public Map<String, Boolean> getActiveSessionStatus(List<String> userIds) {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    if (userIds == null || userIds.isEmpty()) {
      return Collections.emptyMap();
    }

    Map<String, Boolean> statusMap = new LinkedHashMap<>();
    for (String userId : userIds) {
      if (userId != null) {
        statusMap.put(userId, hasActiveSessionInternal(userId));
      }
    }
    return statusMap;
  }

  /**
   * Gets all user IDs with active sessions.
   * Requires administrator permission.
   *
   * @return set of user IDs with active sessions
   * @throws AccessDeniedException
   *           if the caller lacks admin permission
   */
  public Set<String> getAllActiveSessionUserIds() {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    cleanupExpiredSessions();
    if (activeHttpSessions.isEmpty()) {
      return Collections.unmodifiableSet(activeSessions.keySet());
    }
    Set<String> users = new HashSet<>(activeSessions.keySet());
    for (SessionInfo info : activeHttpSessions.values()) {
      users.add(info.userId);
    }
    return Collections.unmodifiableSet(users);
  }

  /**
   * Gets all known users in Jenkins.
   *
   * @return collection of all users
   */
  public Collection<User> getAllUsers() {
    return User.getAll();
  }

  /**
   * Gets the currently authenticated user.
   *
   * @return the current User, or null if not authenticated
   */
  public User getCurrentUser() {
    return User.current();
  }

  /**
   * Gets the current security context.
   *
   * @return the current SecurityContext
   */
  public SecurityContext getSecurityContext() {
    return SecurityContextHolder.getContext();
  }

  /**
   * Gets the security realm used for authentication.
   *
   * @return the SecurityRealm, or null if Jenkins is unavailable
   */
  public SecurityRealm getSecurityRealm() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    return jenkins != null ? jenkins.getSecurityRealm() : null;
  }

  // ==================== Session Query (Admin Only) ====================

  /**
   * Checks if a specific user has an active session.
   * Requires administrator permission.
   *
   * @param userId
   *          the user ID to check
   * @return true if the specified user has an active (non-expired) session
   * @throws AccessDeniedException
   *           if the caller lacks admin permission
   */
  public boolean hasActiveSession(String userId) {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    return hasActiveSessionInternal(userId);
  }

  /**
   * Checks if a specific user has an active session.
   * Requires administrator permission.
   *
   * @param user
   *          the User object to check
   * @return true if the specified user has an active (non-expired) session
   * @throws AccessDeniedException
   *           if the caller lacks admin permission
   */
  public boolean hasActiveSession(User user) {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    if (user == null) {
      return false;
    }
    return hasActiveSessionInternal(user.getId());
  }

  /**
   * Invalidates/removes an active session by its HttpSession.
   *
   * @param session
   *          the HttpSession to invalidate
   */
  public void invalidateSession(HttpSession session) {
    if (session != null) {
      String sessionId = SessionInfo.safeSessionId(session);
      if (sessionId != null) {
        activeHttpSessions.remove(sessionId);
      }
    }
  }

  /**
   * Invalidates/removes an active session for a user.
   * This should be called when a user logs out.
   *
   * @param userId
   *          the user ID to invalidate
   */
  public void invalidateSession(String userId) {
    if (userId == null) {
      return;
    }

    // Invalidate and remove all matching HttpSessions in one pass
    activeHttpSessions.entrySet().removeIf(entry -> {
      SessionInfo info = entry.getValue();
      if (userId.equals(info.userId)) {
        if (info.session != null) {
          try {
            info.session.invalidate();
          } catch (IllegalStateException e) {
            // Session might already be invalidated, ignore
          } finally {
            activeSessions.remove(userId);
          }
        }
        return true;
      }
      return false;
    });
  }

  /**
   * Invalidates/removes an active session for a user.
   *
   * @param user
   *          the User to invalidate
   */
  public void invalidateSession(User user) {
    if (user != null) {
      invalidateSession(user.getId());
    }
  }

  /**
   * Checks if the current user is authenticated (not anonymous).
   *
   * @return true if authenticated
   */
  public boolean isAuthenticated() {
    User user = User.current();
    return user != null && !user.getId().equals("anonymous");
  }

  /**
   * Refreshes the session timestamp for a user (updates last activity time).
   * Also cleans up expired sessions to keep the map size manageable.
   *
   * @param userId
   *          the user ID to refresh
   */
  public void refreshSession(String userId) {
    if (userId != null) {
      // Clean up expired sessions before refreshing
      cleanupExpiredSessions();
      activeSessions.computeIfPresent(userId, (k, v) -> Instant.now());
    }
  }

  /**
   * Registers or refreshes an active session for a user.
   * This should be called when a user authenticates or performs activity.
   * Periodically cleans up expired sessions to prevent memory buildup.
   *
   * @param userId
   *          the user ID to register
   */
  public void registerSession(String userId) {
    registerSession(userId, null);
  }

  /**
   * Registers or refreshes an active session for a user with a real HttpSession.
   *
   * @param userId
   *          the user ID to register
   * @param session
   *          the HttpSession to track (may be null)
   */
  public void registerSession(String userId, HttpSession session) {
    if (userId != null && !userId.isEmpty() && !userId.equals("anonymous")) {
      // Periodically clean up expired sessions (every 100 registrations)
      // This is a simple heuristic to avoid cleaning on every call
      if (activeSessions.size() % 100 == 0) {
        cleanupExpiredSessions();
      }
      Instant now = Instant.now();
      activeSessions.put(userId, now);
      if (session != null) {
        String sessionId = SessionInfo.safeSessionId(session);
        if (sessionId != null) {
          activeHttpSessions.compute(sessionId, (id, existing) -> {
            if (existing == null || !existing.userId.equals(userId)) {
              return new SessionInfo(userId, session, now);
            }
            existing.refresh(now);
            return existing;
          });
        }
      }
    }
  }

  // ==================== Session Configuration ====================

  /**
   * Registers or refreshes an active session for a user.
   *
   * @param user
   *          the User to register
   */
  public void registerSession(User user) {
    if (user != null) {
      registerSession(user.getId(), null);
    }
  }

  // ==================== Internal Methods ====================

  /**
   * Registers or refreshes an active session for a user with a real HttpSession.
   *
   * @param user
   *          the User to register
   * @param session
   *          the HttpSession to track (may be null)
   */
  public void registerSession(User user, HttpSession session) {
    if (user != null) {
      registerSession(user.getId(), session);
    }
  }

  /**
   * Sets the session timeout in seconds.
   * Requires administrator permission.
   *
   * @param timeoutSeconds
   *          the timeout in seconds
   * @throws AccessDeniedException
   *           if the caller lacks admin permission
   */
  public void setSessionTimeoutSeconds(long timeoutSeconds) {
    Jenkins.get().checkPermission(Jenkins.ADMINISTER);
    this.sessionTimeoutSeconds = timeoutSeconds;
  }

  /**
   * Checks if a user has an active HttpSession.
   */
  private boolean hasActiveHttpSession(String userId) {
    if (activeHttpSessions.isEmpty()) {
      return false;
    }
    boolean hasActive = false;
    for (Map.Entry<String, SessionInfo> entry : activeHttpSessions.entrySet()) {
      SessionInfo info = entry.getValue();
      if (userId.equals(info.userId)) {
        if (info.isInvalidated() || isSessionExpired(info.lastActivity)) {
          activeHttpSessions.remove(entry.getKey(), info);
        } else {
          hasActive = true;
        }
      }
    }
    return hasActive;
  }

  /**
   * Internal method to check active session without permission check.
   * Checks if the session exists and has not expired.
   */
  private boolean hasActiveSessionInternal(String userId) {
    if (userId == null || userId.isEmpty()) {
      return false;
    }
    Instant lastActivity = activeSessions.get(userId);
    if (lastActivity == null) {
      return hasActiveHttpSession(userId);
    }
    // Check if session has expired
    if (isSessionExpired(lastActivity)) {
      activeSessions.remove(userId);
      return hasActiveHttpSession(userId);
    }
    return true;
  }

  // ==================== Other Methods ====================

  /**
   * Checks if a session has expired based on last activity time.
   */
  private boolean isSessionExpired(Instant lastActivity) {
    return Instant.now().isAfter(lastActivity.plusSeconds(sessionTimeoutSeconds));
  }

  /**
   * Starts the background cleanup thread that periodically removes expired
   * sessions.
   * This ensures idle sessions are cleaned up even when no HTTP requests occur.
   */
  private void startBackgroundCleanup() {
    if (cleanupExecutor != null && !cleanupExecutor.isShutdown()) {
      return; // Already started
    }

    cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "UserSessionService-cleanup");
      t.setDaemon(true);
      return t;
    });

    cleanupExecutor.scheduleWithFixedDelay(
      this::cleanupExpiredSessions,
      CLEANUP_INTERVAL_MINUTES,
      CLEANUP_INTERVAL_MINUTES,
      TimeUnit.MINUTES
    );

    if (log.isLoggable(java.util.logging.Level.FINE)) {
      String message =
        "Background cleanup thread started (interval: "
          + CLEANUP_INTERVAL_MINUTES
          + " minutes)";
      log.fine(message);
    }
  }

  /**
   * Stops the background cleanup thread.
   */
  private void stopBackgroundCleanup() {
    if (cleanupExecutor != null && !cleanupExecutor.isShutdown()) {
      cleanupExecutor.shutdown();
      try {
        if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
          cleanupExecutor.shutdownNow();
        }
      } catch (InterruptedException e) {
        cleanupExecutor.shutdownNow();
        Thread.currentThread().interrupt();
      }
      log.fine("Background cleanup thread stopped");
    }
  }

  /**
   * Snapshot of an active HTTP session for monitoring.
   */
  @Getter
  @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
  public static final class HttpSessionSnapshot {

    private final Instant createdAt;
    private final Instant lastActivity;
    private final String sessionId;
    private final String userId;
  }

  /**
   * Small data holder for a real HttpSession.
   */
  private static final class SessionInfo {

    private static Instant safeCreationTime(HttpSession session, Instant fallback) {
      if (session == null) {
        return fallback;
      }
      try {
        return Instant.ofEpochMilli(session.getCreationTime());
      } catch (IllegalStateException e) {
        return fallback;
      }
    }

    private static String safeSessionId(HttpSession session) {
      if (session == null) {
        return null;
      }
      try {
        return session.getId();
      } catch (IllegalStateException e) {
        return null;
      }
    }

    private final Instant createdAt;
    private volatile Instant lastActivity;
    private final HttpSession session;

    private final String sessionId;

    private final String userId;

    private SessionInfo(String userId, HttpSession session, Instant lastActivity) {
      this.session = session;
      this.sessionId = safeSessionId(session);
      this.userId = userId;
      this.lastActivity = lastActivity;
      this.createdAt = safeCreationTime(session, lastActivity);
    }

    private boolean isInvalidated() {
      if (session == null) {
        return true;
      }
      try {
        session.getCreationTime();
        return false;
      } catch (IllegalStateException e) {
        return true;
      }
    }

    private void refresh(Instant activity) {
      this.lastActivity = activity;
    }
  }
}
