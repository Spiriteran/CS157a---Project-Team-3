package com.cityrecreation.controller;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;

/**
 * Ends the session of a deactivated account before any servlet sees the request (D-19), including the servlets
 * that read the user id straight from the session. Styles and scripts are skipped. Contains no SQL.
 */
@WebFilter("/*")
public class ActiveAccountFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) req;
        String path = http.getServletPath();
        if (!path.startsWith("/css/") && !path.startsWith("/js/")) {
            Authz.currentUser(http);   // invalidates the session when the account is inactive
        }
        chain.doFilter(req, resp);
    }
}
