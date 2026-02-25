package io.jenkins.plugins.sessions;

import hudson.init.InitMilestone;
import hudson.init.Initializer;
import hudson.model.User;
import hudson.util.PluginServletFilter;
import io.jenkins.plugins.sessions.service.UserSessionService;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

/**
 * HTTP filter that detects logout requests and invalidates user sessions.
 * Also handles session cleanup for expired sessions.
 */
public class UserSessionFilter implements Filter {

  @Initializer(after = InitMilestone.PLUGINS_STARTED)
  public static void init() throws ServletException {
    PluginServletFilter.addFilter(new UserSessionFilter());
  }

  @Override
  public void destroy() {
    // No cleanup needed
  }

  @Override
  public void doFilter(
    ServletRequest request, ServletResponse response, FilterChain chain)
    throws IOException, ServletException {

    if (
      request instanceof HttpServletRequest && response instanceof HttpServletResponse
    ) {
      HttpServletRequest httpRequest = (HttpServletRequest) request;

      String path = httpRequest.getPathInfo();
      if (path == null) {
        path = httpRequest.getRequestURI();
      }

      // Detect logout requests
      if (path != null && (path.endsWith("/logout") || path.endsWith("/exit"))) {
        User currentUser = User.current();
        if (currentUser != null && !currentUser.getId().equals("anonymous")) {
          UserSessionService service = UserSessionService.getInstance();
          if (service != null) {
            service.invalidateSession(currentUser);
            HttpSession session = httpRequest.getSession(false);
            if (session != null) {
              service.invalidateSession(session);
            }
          }
        }
      }

      // Track real HttpSession activity for authenticated users
      User currentUser = User.current();
      if (currentUser != null && !currentUser.getId().equals("anonymous")) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
          UserSessionService service = UserSessionService.getInstance();
          if (service != null) {
            service.registerSession(currentUser, session);
          }
        }
      }

      // Clean up expired sessions periodically (on any request)
      // This ensures expired sessions are removed even if not explicitly checked
      UserSessionService service = UserSessionService.getInstance();
      if (service != null) {
        service.cleanupExpiredSessions();
      }
    }

    // Continue with the filter chain
    chain.doFilter(request, response);
  }

  @Override
  public void init(FilterConfig filterConfig) throws ServletException {
    // No initialization needed
  }
}
