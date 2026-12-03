package com.cityrecreation.controller;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Makes browsers revalidate every response (pages, scripts, styles, JSON) on each load.
 *
 * The WAR stores every file with a 1980 timestamp and Tomcat sends no Cache-Control,
 * so browsers treated old copies of explore.html and js/auth.js as fresh for years and
 * kept showing them after a redeploy. "no-cache" still allows the cached copy, but only
 * after the server confirms it with the ETag (a cheap 304 when nothing changed).
 */
@WebFilter("/*")
public class NoCacheStaticFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        if (resp instanceof HttpServletResponse) {
            ((HttpServletResponse) resp).setHeader("Cache-Control", "no-cache");
        }
        chain.doFilter(req, resp);
    }
}
