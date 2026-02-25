package io.jenkins.plugins.sessions.service;

import hudson.Extension;
import hudson.model.User;
import jenkins.model.Jenkins;
import jenkins.security.ApiTokenProperty;

/**
 * Service for managing API token sessions.
 * Follows Single Responsibility Principle - handles only API token concerns.
 */
@Extension
public class ApiTokenService {

  /**
   * Gets the singleton instance of this service.
   *
   * @return the ApiTokenService instance, or null if Jenkins is unavailable
   */
  public static ApiTokenService getInstance() {
    Jenkins jenkins = Jenkins.getInstanceOrNull();
    if (jenkins != null) {
      return jenkins.getExtensionList(ApiTokenService.class).get(0);
    }
    return null;
  }

  /**
   * Gets the number of API tokens for a user.
   *
   * @param userId
   *          the user ID
   * @return number of API tokens
   */
  public int getApiTokenCount(String userId) {
    User user = User.getById(userId, false);
    if (user != null) {
      ApiTokenProperty property = user.getProperty(ApiTokenProperty.class);
      if (property != null && property.getTokenList() != null) {
        return property.getTokenList().size();
      }
    }
    return 0;
  }

  /**
   * Checks if a user has API tokens configured.
   *
   * @param userId
   *          the user ID
   * @return true if user has API tokens
   */
  public boolean hasApiToken(String userId) {
    User user = User.getById(userId, false);
    if (user != null) {
      ApiTokenProperty property = user.getProperty(ApiTokenProperty.class);
      return property != null
        && property.getTokenList() != null
        && !property.getTokenList().isEmpty();
    }
    return false;
  }
}
