package com.cityrecreation.service;

import com.cityrecreation.model.User;

/**
 * Service contract for account lookups used by sign-in, registration and authorization, and the RSVP
 * lookup used by EventAccess. Preferences, favorites, RSVP changes and comments are served by the
 * servlets with team SQL; the unused service versions were retired in R6 (REMEDIATION_R6.md section 3).
 */
public interface GeneralUserService {

    User authenticate(String email, String password);

    User register(String email, String password, String phoneNum, String roleName);

    boolean markEmailVerified(String email);

    User findByEmail(String email);

    User findById(int userId);

    String getUserRsvp(int userId, int eventId);

}
