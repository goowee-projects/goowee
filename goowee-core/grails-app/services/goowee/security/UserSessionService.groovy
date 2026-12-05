/*
 * Copyright 2021 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.security

import goowee.elements.WebRequestAware
import goowee.tenant.TenantPropertyService
import groovy.transform.CompileStatic
import jakarta.inject.Inject
import jakarta.servlet.ServletContext
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpSession
import org.apache.catalina.Context
import org.apache.catalina.Manager
import org.apache.catalina.Session
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap

/**
 * Owns user session state and lifecycle for sessions managed by embedded Tomcat.
 */
@CompileStatic
class UserSessionService implements WebRequestAware {

    private static final String LOGIN_TIME_ATTRIBUTE = 'LOGIN_TIME'
    private static final String LOGIN_IP_ADDRESS_ATTRIBUTE = 'LOGIN_IP_ADDRESS'
    private static final String LOGIN_DENIED_MESSAGE_ATTRIBUTE = 'LOGIN_DENIED_MESSAGE'
    private static final String SESSION_KEY_ATTRIBUTE = 'USER_SESSION_KEY'
    private static final String TENANT_ID_ATTRIBUTE = 'USER_SESSION_TENANT_ID'
    private static final String CURRENT_USER_ATTRIBUTE = 'CURRENT_USER'
    private static final String USER_AGENT_ATTRIBUTE = 'USER_AGENT'
    private static final String MOBILE_DEVICE_ATTRIBUTE = 'MOBILE_DEVICE'
    private static final String REMEMBER_ME_EXPIRATION_ATTRIBUTE = 'REMEMBER_ME_EXPIRATION_TIME'
    private static final String REMEMBER_ME_TOKEN_ATTRIBUTE = 'REMEMBER_ME_TOKEN'

    private volatile Context tomcatContext
    private final ConcurrentMap<String, Long> revokedRememberMeTokens = new ConcurrentHashMap<>()

    TenantPropertyService tenantPropertyService

    @Inject
    SecurityContextLogoutHandler securityContextLogoutHandler

    @Inject
    TokenBasedRememberMeServices tokenBasedRememberMeServices

    /**
     * Stores the embedded Tomcat context used to inspect and manage active sessions.
     *
     * @param context Tomcat context whose manager owns the sessions
     */
    void initializeTomcat(Context context) {
        tomcatContext = context
    }

    /**
     * Configures the servlet session cookie name from tenant properties.
     *
     * @param servletContext servlet context to configure
     */
    void configureServletContext(ServletContext servletContext) {
        servletContext.sessionCookieConfig.name = tenantPropertyService.getString('SESSION_COOKIE_NAME')
    }

    /**
     * Initializes a user's session timeout, remember-me duration, and session metadata.
     * Does nothing when the supplied user is {@code null}.
     *
     * @param user authenticated user for the session
     */
    void initializeSession(TUser user) {
        if (!user) {
            return
        }

        session.maxInactiveInterval = user.sessionDuration * 60
        configureRememberMe(user.rememberMeDuration)
        register(user)
    }

    /**
     * Returns the user stored in the current session.
     *
     * @return current session user, or {@code null} if none is stored
     */
    TUser getCurrentUser() {
        return session[CURRENT_USER_ATTRIBUTE] as TUser
    }

    /**
     * Returns the tenant ID associated with the current session user.
     *
     * @return session tenant ID, or {@code null} if the session has no user
     */
    String getTenantId() {
        TUser user = resolveUser(session)
        return user ? resolveTenantId(session, user) : null
    }

    /**
     * Stores the current user and tenant ID in the session.
     * Does nothing when the supplied user is {@code null}.
     *
     * @param user user to store in the session
     */
    void setCurrentUser(TUser user) {
        if (!user) {
            return
        }

        session[CURRENT_USER_ATTRIBUTE] =  user
        session[TENANT_ID_ATTRIBUTE] = user.tenant?.tenantId
    }

    /**
     * Stores a message explaining why the current login was denied.
     *
     * @param message login denial message
     */
    void setLoginDeniedMessage(String message) {
        session[LOGIN_DENIED_MESSAGE_ATTRIBUTE] = message
    }

    /**
     * Returns the login denial message stored in the current session.
     *
     * @return login denial message, or {@code null} if none is stored
     */
    String getLoginDeniedMessage() {
        return session[LOGIN_DENIED_MESSAGE_ATTRIBUTE] as String
    }

    /**
     * Checks whether a login denial message is stored in the current session.
     *
     * @return {@code true} if login has been denied for the current session
     */
    Boolean isLoginDenied() {
        return getLoginDeniedMessage() != null
    }

    /**
     * Configures remember-me cookie settings and, when provided, its validity duration.
     *
     * @param duration remember-me validity in minutes, or {@code null} to leave the token duration unchanged
     */
    void configureRememberMe(Integer duration) {
        tokenBasedRememberMeServices.cookieName = tenantPropertyService.getString('REMEMBER_ME_COOKIE_NAME', true)
        tokenBasedRememberMeServices.alwaysRemember = false
        if (duration != null) {
            tokenBasedRememberMeServices.tokenValiditySeconds = duration * 60
        }
    }

    /**
     * Logs out the current request, clears remember-me state, and invalidates the session.
     * Does nothing when there is no active web request.
     */
    void logout() {
        if (!hasRequest()) {
            return
        }

        configureRememberMe(null)
        securityContextLogoutHandler.logout(request, response, null)
        tokenBasedRememberMeServices.logout(request, response, null)
        invalidateSession(session)
    }

    /**
     * Checks the current remember-me cookie and updates its expiration metadata in the session.
     * A revoked token causes logout and redirects the request to the login page.
     *
     * @return {@code false} when a revoked token caused a redirect; otherwise {@code true}
     */
    boolean handleRequest() {
        if (!hasRequest()) {
            return true
        }

        try {
            String cookieName = tenantPropertyService.getString('REMEMBER_ME_COOKIE_NAME')
            if (!cookieName) {
                return true
            }

            String cookieValue
            Cookie[] cookies = request.cookies
            if (cookies) {
                for (Cookie cookie in cookies) {
                    if (cookie.name == cookieName) {
                        cookieValue = cookie.value
                        break
                    }
                }
            }

            if (isRememberMeRevoked(cookieValue)) {
                logout()
                response.sendRedirect(request.contextPath + '/authentication/login')
                return false
            }

            TUser user = resolveUser(session)
            if (!user) {
                return true
            }

            updateRememberMeExpiration(cookieValue)

        } catch (IllegalStateException ignored) {
            // The session may be invalidated while the request is being processed.
        }

        return true
    }

    /**
     * Assigns a stable session key and records login time, remote address, user agent, and tenant.
     *
     * @param user authenticated user to associate with the session
     */
    private void register(TUser user) {
        if (!user) {
            return
        }


        getOrCreateSessionKey(session)
        session.setAttribute(TENANT_ID_ATTRIBUTE, user.tenant?.tenantId)

        if (session[LOGIN_TIME_ATTRIBUTE] == null) {
            session[LOGIN_TIME_ATTRIBUTE] = System.currentTimeMillis()
            session[LOGIN_IP_ADDRESS_ATTRIBUTE] = request?.remoteAddr

            String userAgent = request?.getHeader('User-Agent')
            if (userAgent) session[USER_AGENT_ATTRIBUTE] = userAgent
        }
    }

    /**
     * Decodes the remember-me cookie expiration and stores its expiration time and fingerprint.
     * Invalid or missing cookies clear the session's remember-me metadata.
     *
     * @param cookieValue remember-me cookie value
     */
    private void updateRememberMeExpiration(String cookieValue) {
        try {
            if (!cookieValue) {
                clearRememberMeAttributes(session)
                return
            }

            String paddedCookieValue = cookieValue
            while (paddedCookieValue.length() % 4 != 0) {
                paddedCookieValue += '='
            }

            String cookieContents = new String(
                Base64.getDecoder().decode(paddedCookieValue),
                StandardCharsets.UTF_8,
            )
            int firstDelimiter = cookieContents.indexOf(':')
            int secondDelimiter = cookieContents.indexOf(':', firstDelimiter + 1)
            if (firstDelimiter < 0 || secondDelimiter < 0) {
                clearRememberMeAttributes(session)
                return
            }

            String expirationValue = URLDecoder.decode(
                cookieContents.substring(firstDelimiter + 1, secondDelimiter),
                StandardCharsets.UTF_8,
            )
            session[REMEMBER_ME_EXPIRATION_ATTRIBUTE] = Long.parseLong(expirationValue)
            session[REMEMBER_ME_TOKEN_ATTRIBUTE] = fingerprint(cookieValue)

        } catch (IllegalArgumentException ignored) {
            clearRememberMeAttributes(session)

        } catch (IllegalStateException ignored) {
            // The session may be invalidated while the request is being processed.
        }
    }

    /**
     * Checks whether a remember-me cookie fingerprint is currently revoked.
     * Expired revocation entries are removed when encountered.
     *
     * @param cookieValue remember-me cookie value
     * @return {@code true} if the token is revoked and has not expired
     */
    boolean isRememberMeRevoked(String cookieValue) {
        if (!cookieValue) {
            return false
        }

        String tokenFingerprint = fingerprint(cookieValue)
        Long expirationTime = revokedRememberMeTokens.get(tokenFingerprint)
        if (!expirationTime) return false
        if (expirationTime > System.currentTimeMillis()) return true

        revokedRememberMeTokens.remove(tokenFingerprint, expirationTime)
        return false
    }

    /**
     * Lists valid, active user sessions, optionally filtering by tenant and user name fields.
     * Each result includes login, access, expiration, and remember-me metadata.
     *
     * @param tenantId tenant ID to filter by, or {@code null} for no tenant filter
     * @param includeAllTenants whether sessions from tenants other than {@code tenantId} are included
     * @param search optional case-insensitive search text for username, first name, or last name
     * @return matching session details sorted by tenant and username
     */
    List<Map<String, Object>> list(String tenantId, Boolean includeAllTenants, String search = null) {
        Manager currentManager = findManager()
        if (!currentManager) {
            return []
        }

        String searchFilter = search?.trim()?.toLowerCase(Locale.ROOT)
        long now = System.currentTimeMillis()
        List<Map<String, Object>> result = []

        for (Session tomcatSession in currentManager.findSessions()) {
            try {
                boolean valid = tomcatSession.valid

                HttpSession httpSession = tomcatSession.session
                TUser user = resolveUser(httpSession)
                if (!valid) continue
                if (!user) continue

                int timeout = httpSession.maxInactiveInterval
                long lastAccessedTime = httpSession.lastAccessedTime
                boolean hasNotTimedOut = timeout <= 0 || now - lastAccessedTime < timeout * 1000L
                if (!hasNotTimedOut) continue
                if (!matchesUser(user.username, user.firstname, user.lastname, searchFilter)) continue

                String userTenantId = resolveTenantId(httpSession, user)
                if (tenantId && userTenantId != tenantId) continue
                if (!includeAllTenants && userTenantId != tenantId) continue

                Long rememberMeExpirationTime = httpSession.getAttribute(REMEMBER_ME_EXPIRATION_ATTRIBUTE) as Long
                Long loginTime = httpSession.getAttribute(LOGIN_TIME_ATTRIBUTE) as Long

                result.add([
                    id                       : getOrCreateSessionKey(httpSession),
                    tenant                   : userTenantId,
                    username                 : user.username,
                    firstname                : user.firstname,
                    lastname                 : user.lastname,
                    loginTime                : loginTime ? LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(loginTime),
                        ZoneId.systemDefault(),
                    ) : null,
                    loginIpAddress           : httpSession.getAttribute(LOGIN_IP_ADDRESS_ATTRIBUTE) as String,
                    userAgent                : httpSession.getAttribute(USER_AGENT_ATTRIBUTE) as String,
                    isMobile                 : httpSession.getAttribute(MOBILE_DEVICE_ATTRIBUTE) as Boolean,
                    lastAccessedTime         : LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(lastAccessedTime),
                        ZoneId.systemDefault(),
                    ),
                    expirationTime           : timeout > 0 ? LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(lastAccessedTime + timeout * 1000L),
                        ZoneId.systemDefault(),
                    ) : null,
                    rememberMeExpirationTime: rememberMeExpirationTime ? LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(rememberMeExpirationTime),
                        ZoneId.systemDefault(),
                    ) : null,
                ] as Map)
            } catch (IllegalStateException ignored) {
                // The session may be invalidated while the list is being built.
            }
        }

        result.sort { Map<String, Object> left, Map<String, Object> right ->
            int tenantComparison = ((String) left.tenant).compareToIgnoreCase((String) right.tenant)
            if (tenantComparison != 0) return tenantComparison
            return ((String) left.username).compareToIgnoreCase((String) right.username)
        }

        return result
    }

    /**
     * Invalidates a session by its session key, subject to the supplied tenant scope.
     *
     * @param sessionKey stable session key returned by {@link #list(String, Boolean, String)}
     * @param tenantId tenant ID allowed for the operation
     * @param includeAllTenants whether to allow disconnecting sessions across tenants
     */
    void disconnect(String sessionKey, String tenantId, Boolean includeAllTenants) {
        if (!sessionKey) {
            return
        }

        Manager currentManager = findManager()
        if (!currentManager) {
            return
        }

        for (Session tomcatSession in currentManager.findSessions()) {
            try {
                HttpSession httpSession = tomcatSession.session
                if (httpSession.getAttribute(SESSION_KEY_ATTRIBUTE) != sessionKey) continue

                TUser user = resolveUser(httpSession)
                String userTenantId = user ? resolveTenantId(httpSession, user) : null
                if (!user || (!includeAllTenants && userTenantId != tenantId)) return

                invalidateSession(httpSession)
                return
            } catch (IllegalStateException ignored) {
                // The session may already have been invalidated or expired.
            }
        }
    }

    /**
     * Invalidates all other active sessions belonging to the supplied user in the same tenant.
     *
     * @param user user whose other sessions should be disconnected
     */
    void disconnectOtherSessions(TUser user) {
        if (!user) {
            return
        }

        Manager currentManager = findManager()
        if (!currentManager) {
            return
        }

        for (Session tomcatSession in currentManager.findSessions()) {
            try {
                HttpSession httpSession = tomcatSession.session
                if (httpSession.id == session.id) continue

                TUser sessionUser = resolveUser(httpSession)
                if (!isSameUser(httpSession, sessionUser, user)) {
                    continue
                }

                invalidateSession(httpSession)

            } catch (IllegalStateException ignored) {
                // The session may already have been invalidated or expired.
            }
        }
    }

    /**
     * Reads the user stored in a Tomcat HTTP session.
     *
     * @param httpSession session to inspect
     * @return stored user, or {@code null} if the session has no user
     */
    private TUser resolveUser(HttpSession httpSession) {
        return httpSession[CURRENT_USER_ATTRIBUTE] as TUser
    }

    /**
     * Checks whether a session belongs to the same user and tenant as the supplied user.
     *
     * @param httpSession session whose tenant metadata is inspected
     * @param sessionUser user stored in that session
     * @param currentUser user to compare against
     * @return {@code true} if both user ID and tenant ID match
     */
    private boolean isSameUser(HttpSession httpSession, TUser sessionUser, TUser currentUser) {
        return sessionUser && currentUser &&
            sessionUser.id == currentUser.id &&
            resolveTenantId(httpSession, sessionUser) == currentUser.tenant?.tenantId
    }

    /**
     * Resolves a session's tenant ID, caching the user's tenant ID in the session when missing.
     *
     * @param httpSession session to inspect and update
     * @param user user associated with the session
     * @return tenant ID, or {@code null} if it cannot be resolved
     */
    private String resolveTenantId(HttpSession httpSession, TUser user) {
        String tenantId = httpSession[TENANT_ID_ATTRIBUTE] as String
        if (!tenantId) {
            tenantId = user.tenant?.tenantId
            if (tenantId) httpSession[TENANT_ID_ATTRIBUTE] = tenantId
        }
        return tenantId
    }

    /**
     * Checks whether a user name, first name, or last name contains the supplied search text.
     *
     * @param username username to search
     * @param firstname first name to search
     * @param lastname last name to search
     * @param filter case-insensitive search text, or {@code null} or blank for no filtering
     * @return {@code true} if any supplied name matches
     */
    private static boolean matchesUser(String username, String firstname, String lastname, String filter) {
        if (!filter) return true

        String normalizedFilter = filter.toLowerCase(Locale.ROOT)
        return [username, firstname, lastname].any { String value ->
            value && value.toLowerCase(Locale.ROOT).contains(normalizedFilter)
        }
    }

    /**
     * Revokes a session's unexpired remember-me token, then invalidates the HTTP session.
     *
     * @param httpSession session to invalidate
     */
    private void invalidateSession(HttpSession httpSession) {
        if (!httpSession) {
            return
        }

        String rememberMeToken = httpSession[REMEMBER_ME_TOKEN_ATTRIBUTE] as String
        Long rememberMeExpirationTime = httpSession[REMEMBER_ME_EXPIRATION_ATTRIBUTE] as Long
        if (rememberMeToken && rememberMeExpirationTime && rememberMeExpirationTime > System.currentTimeMillis()) {
            removeExpiredRevocations()
            revokedRememberMeTokens.put(rememberMeToken, rememberMeExpirationTime)
        }

        httpSession.invalidate()
    }

    /**
     * Returns the session's stable key, generating and storing one when absent.
     *
     * @param httpSession session whose key is requested
     * @return stable session key
     */
    private static String getOrCreateSessionKey(HttpSession httpSession) {
        synchronized (httpSession) {
            String sessionKey = httpSession[SESSION_KEY_ATTRIBUTE] as String
            if (!sessionKey) {
                sessionKey = UUID.randomUUID().toString()
                httpSession[SESSION_KEY_ATTRIBUTE] = sessionKey
            }
            return sessionKey
        }
    }

    /**
     * Removes remember-me expiration and token fingerprint attributes from a session.
     *
     * @param httpSession session to clear
     */
    private static void clearRememberMeAttributes(HttpSession httpSession) {
        httpSession.removeAttribute(REMEMBER_ME_EXPIRATION_ATTRIBUTE)
        httpSession.removeAttribute(REMEMBER_ME_TOKEN_ATTRIBUTE)
    }

    /**
     * Creates a SHA-256 fingerprint for a remember-me cookie value.
     *
     * @param cookieValue remember-me cookie value
     * @return Base64-encoded SHA-256 fingerprint
     */
    private static String fingerprint(String cookieValue) {
        byte[] digest = MessageDigest.getInstance('SHA-256').digest(cookieValue.getBytes(StandardCharsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }

    /**
     * Removes expired entries from the in-memory remember-me revocation map.
     */
    private void removeExpiredRevocations() {
        long now = System.currentTimeMillis()
        for (Map.Entry<String, Long> entry in revokedRememberMeTokens.entrySet()) {
            if (entry.value <= now) {
                revokedRememberMeTokens.remove(entry.key, entry.value)
            }
        }
    }

    /**
     * Returns the session manager for the initialized Tomcat context.
     *
     * @return Tomcat session manager, or {@code null} if the context is unavailable
     */
    private Manager findManager() {
        Context context = tomcatContext
        return context?.manager
    }

}
