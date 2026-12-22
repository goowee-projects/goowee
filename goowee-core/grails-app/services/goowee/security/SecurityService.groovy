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

import goowee.application.ApplicationPropertyService
import goowee.application.GooweeApplication
import goowee.commons.utils.StringUtils
import goowee.elements.ElementsException
import goowee.elements.LinkGeneratorAware
import goowee.elements.WebRequestAware
import goowee.elements.core.Feature
import goowee.elements.core.Menu
import goowee.elements.core.PrettyPrinterDecimalFormat
import goowee.elements.pages.Shell
import goowee.elements.pages.ShellService
import goowee.elements.style.GuiStyle
import goowee.tenant.*
import goowee.utils.EnvUtils
import goowee.utils.LocaleUtils
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.multitenancy.WithoutTenant
import grails.gorm.transactions.Transactional
import grails.plugin.springsecurity.SpringSecurityService
import grails.plugin.springsecurity.SpringSecurityUtils
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import jakarta.servlet.http.HttpServletRequest
import org.springframework.transaction.annotation.Propagation

import java.time.LocalDateTime

/**
 * Provides authentication and authorization checks, user and group management,
 * and login lifecycle and landing page support.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@WithoutTenant
@CompileStatic
class SecurityService implements WebRequestAware, LinkGeneratorAware {

    public static final String GROUP_SUPERADMINS = 'SUPERADMINS'
    public static final String GROUP_DEVELOPERS = 'DEVELOPERS'
    public static final String GROUP_ADMINS = 'ADMINS'
    public static final String GROUP_USERS = 'USERS'

    public static final String ROLE_USER_MANAGER = 'ROLE_USER_MANAGER'
    public static final String ROLE_SUPERADMIN = 'ROLE_SUPERADMIN'
    public static final String ROLE_DEVELOPER = 'ROLE_DEVELOPER'
    public static final String ROLE_ADMIN = 'ROLE_ADMIN'
    public static final String ROLE_USER = 'ROLE_USER'

    public static final String USERNAME_SUPERADMIN = 'super'
    public static final String USERNAME_ADMIN = 'admin'

    SpringSecurityService springSecurityService
    GooweeApplication gooweeApplication
    ApplicationPropertyService applicationPropertyService
    AuthenticationProviderService authenticationProviderService
    TenantPropertyService tenantPropertyService
    ShellService shellService
    TenantService tenantService
    AuditService auditService
    UserSessionService userSessionService

    /**
     * Registers security-related pretty printers and the superadmin and admin application features.
     */
    void init() {
        gooweeApplication.registerPrettyPrinter(TTenant, '${it.tenantId}')
        gooweeApplication.registerPrettyPrinter(TUser, '${it.fullname}')
        gooweeApplication.registerPrettyPrinter(TRoleGroup, '${it.name}')
        gooweeApplication.registerPrettyPrinter('LANDING_PAGE', '${it.text}')

        gooweeApplication.registerFeature(
            namespace: 'security',
            controller: 'superadmin',
            icon: 'fa-cog',
            order: 10000000,
            authorities: [ROLE_SUPERADMIN],
        )
        gooweeApplication.registerFeature(
            namespace: 'security',
            controller: 'admin',
            icon: 'fa-cog',
            order: 9000000,
            authorities: [ROLE_ADMIN, ROLE_USER_MANAGER],
        )
    }

    /**
     * Installs the default security groups, security authority, and superadmin account.
     */
    void install() {
        String defaultTenantId = tenantService.defaultTenantId
        createGroup(failOnError: true, ignoreGroupNameCollisions: true, tenantId: defaultTenantId, name: GROUP_USERS, authorities: [ROLE_USER], deletable: false)
        createGroup(failOnError: true, ignoreGroupNameCollisions: true, tenantId: defaultTenantId, name: GROUP_SUPERADMINS, authorities: [ROLE_SUPERADMIN], deletable: false)
        createAuthority(ROLE_USER_MANAGER)

        createSystemUser(
            tenantId: defaultTenantId,
            groups: [GROUP_SUPERADMINS],
            firstname: 'Super',
            lastname: 'Admin',
            username: USERNAME_SUPERADMIN,
            password: USERNAME_SUPERADMIN,
            sessionDuration: EnvUtils.isDevelopment() ? 60 : 5, // always 5 minutes in production for the SuperAdmin
            rememberMeDuration: EnvUtils.isDevelopment() ? 12 * 60 : 5, // always 5 minutes in production for the SuperAdmin
            canChangePassword: true,
            closeOtherSessions: true,
        )
    }

    /**
     * Installs default groups and an admin account for the current tenant, and initializes
     * tenant-specific login and session properties.
     */
    @CurrentTenant
    void tenantInstall() {
        String tenantId = tenantService.currentTenantId

        createGroup(failOnError: true, ignoreGroupNameCollisions: true, tenantId: tenantId, name: GROUP_USERS, authorities: [ROLE_USER], deletable: false)
        createGroup(failOnError: true, ignoreGroupNameCollisions: true, tenantId: tenantId, name: GROUP_DEVELOPERS, authorities: [ROLE_DEVELOPER], deletable: false)
        createGroup(failOnError: true, ignoreGroupNameCollisions: true, tenantId: tenantId, name: GROUP_ADMINS, authorities: [ROLE_ADMIN], deletable: false)

        createSystemUser(
            tenantId: tenantId,
            username: 'admin',
            password: 'admin',
            firstname: tenantId.toUpperCase(),
            lastname: 'Admin',
            sessionDuration: EnvUtils.isDevelopment() ? 60 : 15, // defaults to 15 minutes in production for the Admin
            rememberMeDuration: EnvUtils.isDevelopment() ? 12 * 60 : 15, // defaults to 15 minutes in production for the Admin
            closeOtherSessions: true,
            admin: true,
        )

        tenantPropertyService.setString('SESSION_COOKIE_NAME', gooweeApplication.applicationName.toUpperCase() + '-SESSION')
        tenantPropertyService.setString('REMEMBER_ME_COOKIE_NAME', gooweeApplication.applicationName.toUpperCase() + '-REMEMBER-ME')

        tenantPropertyService.setString('LOGIN_LANDING_URL', '')
        tenantPropertyService.setString('LOGOUT_LANDING_URL', '')
        tenantPropertyService.setString('LOGIN_REGISTRATION_URL', '')
        tenantPropertyService.setString('LOGIN_PASSWORD_RECOVERY_URL', '')
        tenantPropertyService.setString('LOGIN_COPY', 'Copyright &copy; <a href="https://goowee.org" target="_blank">Goowee</a><br/>All rights reserved')

        tenantPropertyService.setString('LOGIN_BACKGROUND_IMAGE', linkPublicResource(tenantId, '/brand/login-background.jpg', false))
        tenantPropertyService.setString('LOGIN_LOGO', linkPublicResource(tenantId, '/brand/login-logo.png', false))
        tenantPropertyService.setString('LOGIN_LOGO_TAG', '')
    }

    /**
     * Registers the superadmin, admin, and security-user features.
     */
    void registerFeatures() {
        registerAdminFeatures()
        registerSuperadminFeatures()
        registerSecurityUserFeatures()
    }

    /**
     * Registers the built-in features available to superadmins.
     */
    private void registerSuperadminFeatures() {
        gooweeApplication.registerSuperadminFeature(
            controller: 'tenant',
            icon: 'fa-house-user',
        )
        gooweeApplication.registerSuperadminFeature(
            controller: 'connectionSource',
            icon: 'fa-plug',
        )
        gooweeApplication.registerSuperadminFeature(
            controller: 'applicationProperty',
            icon: 'fa-tools',
        )
        gooweeApplication.registerSuperadminFeature(
            controller: 'monitoring',
            icon: 'fa-chart-simple',
            targetNew: true,
        )
        gooweeApplication.registerSuperadminFeature(
            controller: 'sysinfo',
            icon: 'fa-info-circle',
        )
    }

    /**
     * Registers the built-in administrative features.
     */
    private void registerAdminFeatures() {
        registerSecurityFeature(
            controller: 'user',
            icon: 'fa-user',
        )
        registerSecurityFeature(
            controller: 'group',
            icon: 'fa-user-shield',
        )
        gooweeApplication.registerAdminFeature(
            controller: 'authenticationProvider',
            icon: 'fa-shield-halved',
        )
        gooweeApplication.registerAdminFeature(
            controller: 'audit',
            icon: 'fa-book',
        )
        gooweeApplication.registerAdminFeature(
            controller: 'tenantProperty',
            icon: 'fa-tools',
        )
    }

    /**
     * Registers the profile, logout, and developer features available to users.
     */
    private void registerSecurityUserFeatures() {
        gooweeApplication.registerUserFeature(
            namespace: 'security',
            controller: 'userProfile',
            icon: 'fa-user-circle',
            order: 10000010,
        )
        gooweeApplication.registerUserFeature(
            namespace: 'security',
            controller: 'authentication',
            action: 'logout',
            icon: 'fa-power-off',
            confirmMessage: 'feature.security.authentication.logout.confirm',
            direct: true,
            order: 10000020,
        )

        gooweeApplication.registerDeveloperUserFeature(
            order: 10000030,
        )
        gooweeApplication.registerDeveloperUserFeature(
            controller: 'shell',
            action: 'toggleClientLogs',
            icon: 'fa-bug',
            order: 10000040,
        )
        gooweeApplication.registerDeveloperUserFeature(
            controller: 'shell',
            action: 'toggleDevHints',
            icon: 'fa-key',
            order: 10000050,
        )
        gooweeApplication.registerDeveloperUserFeature(
            controller: 'dataExplorer',
            icon: 'fa-table',
            targetNew: true,
            order: 10000060,
        )

        if (EnvUtils.isDevelopment()) {
            gooweeApplication.registerDeveloperUserFeature(
                controller: 'connectionSource',
                action: 'h2Console',
                icon: 'fa-database',
                targetNew: true,
                order: 10000070,
            )
        }
    }

    /**
     * Registers a feature into the "System Administration" area.
     * To be used when creating features accessible only by users with the ROLE_USER_MANAGER authority.
     *
     * @param args feature registration properties, including the controller name
     */
    void registerSecurityFeature(Map args) {
        Feature newFeature = gooweeApplication.getFeature(args.controller as String)
        if (!newFeature) {
            args.parent = 'admin'
            args.namespace = 'security'
            args.authorities = [ROLE_USER_MANAGER]
            gooweeApplication.registerFeature(args)
        }
    }

    /**
     * Configures remember-me authentication for the named user, or clears the duration when
     * no username is supplied. Superadmin lookups use the default tenant.
     *
     * @param username username whose remember-me duration should be applied
     */
    @CurrentTenant
    @CompileDynamic
    void initializeRememberMe(String username = null) {
        if (!username) {
            userSessionService.configureRememberMe(null)
            return
        }

        String tenantId = tenantService.defaultTenantId
        if (!USERNAME_SUPERADMIN.equalsIgnoreCase(username)) {
            tenantId = tenantService.getTenantIdByRequest(request) ?: tenantId
        }

        TUser user = getUserByTenantIdAndUsername(tenantId, username)
        if (user) {
            userSessionService.configureRememberMe(user.rememberMeDuration)
        }
    }

    /**
     * Applies the current user's language and display preferences to the request and configures
     * the shell menus for the user's authorities.
     */
    @CurrentTenant
    void initializeShell() {
        TUser user = getCurrentUser()
        fontSize = user.fontSize
        mobileFontSize = user.mobileFontSize
        guiStyle = user.guiStyle

        Shell shell = shellService.shell
        shell.setUser(currentUsername, user.firstname, user.lastname)
        initializeLanguages(user, shell)
        setMenuVisibility(shell.menu)
        setMenuVisibility(shell.userMenu)
    }

    /**
     * Initializes the current language and the language menu for the current tenant.
     *
     * @param user current user
     * @param shell current application shell
     */
    private void initializeLanguages(TUser user, Shell shell) {
        List<String> availableLanguages = tenantService.availableLanguages
        String defaultLanguage = tenantService.getDefaultLanguage()
        currentLanguage = (user?.language in availableLanguages) ? user.language : defaultLanguage

        shell.userMenu.createFromFeature(shell.config.features.user)
        Integer order = -1000000
        for (String language in availableLanguages) {
            shell.userMenu.addItem([
                id: "language-${language}",
                text: 'default.language.' + language,
                image: 'libs/flags/' + LocaleUtils.getFlagCode(language) + '.svg',
                controller: 'shell',
                action: 'switchLanguage',
                params: [id: language],
                authorities: [ROLE_USER],
                order: order++,
            ])
        }
        if (availableLanguages) {
            shell.userMenu.addItem([
                id: 'language-separator',
                separator: true,
                authorities: [ROLE_USER],
                order: order,
            ])
        }
    }

    /**
     * Sets menu item visibility according to the current user's authorities, recursively.
     * Superadmins are granted visibility for each item.
     *
     * @param menu menu whose items should be configured
     */
    private void setMenuVisibility(Menu menu) {
        List<Menu> items = menu.items
        for (item in items) {
            List<String> authorities = []
            if (ROLE_SUPERADMIN !in item.authorities) {
                authorities.add(ROLE_SUPERADMIN)
            }
            authorities.addAll(item.authorities)

            item.display = isAnyGranted(authorities as String[])
            setMenuVisibility(item)
        }
    }

    /**
     * Checks whether the current user has the admin role.
     *
     * @return {@code true} if the current user is an admin
     */
    Boolean isAdmin() {
        return isAnyGranted(ROLE_ADMIN)
    }

    /**
     * Checks whether the current user has the superadmin role.
     *
     * @return {@code true} if the current user is a superadmin
     */
    Boolean isSuperAdmin() {
        return isAnyGranted(ROLE_SUPERADMIN)
    }

    /**
     * Checks whether the supplied user belongs to the superadmins group.
     *
     * @param user user to check
     * @return {@code true} if the user belongs to the superadmins group
     */
    Boolean isSuperAdmin(TUser user) {
        if (!user) {
            return false
        }

        return user.authorities.find { it.name == GROUP_SUPERADMINS } != null
    }

    /**
     * Checks whether the current user has the developer role.
     *
     * @return {@code true} if the current user is a developer
     */
    Boolean isDeveloper() {
        return isAnyGranted(ROLE_DEVELOPER)
    }

    /**
     * Checks whether the supplied user belongs to the admins group.
     *
     * @param user user to check
     * @return {@code true} if the user belongs to the admins group
     */
    Boolean isAdmin(TUser user) {
        if (!user) {
            return false
        }

        return user.authorities.find { it.name == GROUP_ADMINS } != null
    }

    /**
     * Finds the named user in the current tenant and checks whether they belong to the admins group.
     *
     * @param username username to check
     * @return {@code true} if the matching user belongs to the admins group
     */
    Boolean isAdmin(String username) {
        String tenantId = tenantService.currentTenantId
        TUser user = getUserByTenantIdAndUsername(tenantId, username)
        return isAdmin(user)
    }

    /**
     * Checks whether the current user has at least one of the specified authorities.
     *
     * @param roles authorities to check
     *
     * @return {@code true} if the current user has any of the authorities
     */
    Boolean isAnyGranted(String... roles) {
        return SpringSecurityUtils.ifAnyGranted(roles.join(','))
    }

    /**
     * Checks whether a user is currently authenticated.
     *
     * @return {@code true} if a user is logged in
     */
    Boolean isLoggedIn() {
        return springSecurityService.isLoggedIn()
    }

    /**
     * Returns the authorities of the current authenticated principal.
     *
     * @return current principal authorities
     */
    List getCurrentUserAuthorities() {
        return (List) SpringSecurityUtils.getPrincipalAuthorities()
    }

    /**
     * Returns the current authenticated user, optionally reloading it from persistent storage.
     *
     * @param reload whether to reload the user instead of using the session copy
     * @return current user, creating a user record from the authenticated principal if necessary;
     * {@code null} if no user is logged in
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    TUser getCurrentUser(Boolean reload = false) {
        if (!springSecurityService.isLoggedIn()) {
            return null
        }

        TUser currentUser = userSessionService.getCurrentUser()
        if (currentUser && !reload) {
            return currentUser
        }

        Object principal = springSecurityService.principal
        String username = (principal['username'] as String).toLowerCase()
        Serializable userId = principal['id'] as Serializable

        // Usernames can repeat across tenants; the authenticated principal identifies the exact user by ID.
        String tenantId = tenantService.currentTenantId
        TUser user = userId ? getUser(userId) : getUserByTenantIdAndUsername(tenantId, username)
        if (!user) {
            user = createUser(
                failOnError: true,
                tenantId: tenantId,
                username: username,
                password: StringUtils.generateRandomToken(),
            )
        }

        userSessionService.setCurrentUser(user)
        return user
    }

    /**
     * Returns the username of the current authenticated user.
     *
     * @return current username, or {@code null} if no user is logged in
     */
    String getCurrentUsername() {
        return getCurrentUser()?.username
    }

    /**
     * Persists the current language for the authenticated user. Intended for internal use.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void saveCurrentUserLanguage() {
        TUser currentUser = getUserByUsername(currentUsername)
        currentUser.language = currentLanguage
        currentUser.save(flush: true, failOnError: true)
    }

    /**
     * Registers an application boot event to run after a user logs in.
     *
     * @param closure code to execute after login; defaults to an empty closure
     */
    void afterLogin(@DelegatesTo(SecurityService) Closure closure = { /* No setup */ }) {
        gooweeApplication.registerBootEvent('afterLogin', closure)
    }

    /**
     * Registers an application boot event to run after a user logs out.
     *
     * @param closure code to execute after logout
     */
    void afterLogout(@DelegatesTo(SecurityService) Closure closure) {
        gooweeApplication.registerBootEvent('afterLogout', closure)
    }

    /**
     * Completes login setup, runs registered after-login events, and records the login in the audit log.
     * Intended for internal use.
     */
    @CurrentTenant
    void executeAfterLogin() {
        TUser user = currentUser
        if (user.closeOtherSessions) {
            userSessionService.disconnectOtherSessions(user)
        }

        userSessionService.initializeSession(user)
        initializeShell()

        // Executes custom login code
        String tenantId = tenantService.currentTenantId
        gooweeApplication.executeBootEvents(tenantId, 'afterLogin', session)

        log.info "'${tenantId.toUpperCase()}' TENANT - Login '${currentUsername}', language '${currentLanguage}', authorised for ${currentUserAuthorities}"
        auditService.log(AuditOperation.LOGIN, currentUserAuthorities.join(', '))
    }

    /**
     * Marks the current login as denied with the supplied message. The first denial message is retained.
     *
     * @param message reason to display for denying the login
     * @throws ElementsException if the message is empty
     */
    void denyLogin(String message) {
        if (!message) {
            throw new ElementsException("A deny message must be provided.")
        }

        if (isLoginDenied()) {
            return
        }

        userSessionService.setLoginDeniedMessage(message)
    }

    /**
     * Checks whether the current login has been denied.
     *
     * @return {@code true} if a denial message has been recorded
     */
    Boolean isLoginDenied() {
        return userSessionService.isLoginDenied()
    }

    /**
     * Returns the current login denial message.
     *
     * @return denial message, or {@code null} if login has not been denied
     */
    String getLoginDeniedMessage() {
        return userSessionService.getLoginDeniedMessage()
    }

    /**
     * Records the logout, runs registered after-logout events, and logs out the session.
     * Intended for internal use.
     */
    @CurrentTenant
    void executeAfterLogout() {
        auditService.log(AuditOperation.LOGOUT, "-")
        gooweeApplication.executeBootEvents(tenantService.currentTenantId, 'afterLogout')
        userSessionService.logout()
    }

    /**
     * Resolves the landing page configured for the current user, tenant users group, or tenant.
     * Superadmins have no configured landing page here.
     *
     * @return landing page path, or an empty string when no page is configured
     */
    @CompileDynamic
    String getUserLandingPage() {
        if (!isLoggedIn()) {
            return ''
        }

        if (isSuperAdmin()) {
            return ''
        }

        TRoleGroup currentUserGroup = currentUser.defaultGroup

        // User configured DEFAULT GROUP
        if (currentUserGroup && currentUserGroup.landingPage) {
            return '/' + currentUserGroup.landingPage

        } else { // USERS Group (applies to all users of a tenant)
            TTenant currentTenant = tenantService.currentTenant
            TRoleGroup usersGroup = TRoleGroup.findByTenantAndName(currentTenant, GROUP_USERS)
            if (usersGroup && usersGroup.landingPage) {
                return '/' + usersGroup.landingPage
            }
        }

        // Application defined landing page (applies to ALL users)
        return tenantPropertyService.getString('LOGIN_LANDING_URL', true)
    }

    /**
     * Resolves the post-login destination from the request parameter, user landing page,
     * shell URL mapping, or the application root, in that order.
     *
     * @return destination path after login
     */
    String getLoginLandingPage() {
        String shellUrlMapping = tenantPropertyService.getString('SHELL_URL_MAPPING', true)
        String loginLandingPage = userLandingPage
        String urlLandingPage = requestParams.landingPage

        return urlLandingPage ?: loginLandingPage ?: shellUrlMapping ?: '/shell'
    }

    /**
     * Resolves the post-logout destination from the request parameter, tenant property,
     * shell URL mapping, or the application root, in that order.
     *
     * @return destination path after logout
     */
    String getLogoutLandingPage() {
        String shellUrlMapping = tenantPropertyService.getString('SHELL_URL_MAPPING', true)
        String logoutLandingPage = tenantPropertyService.getString('LOGOUT_LANDING_URL', true)
        String urlLandingPage = requestParams.landingPage

        return urlLandingPage ?: logoutLandingPage ?: shellUrlMapping ?: '/'
    }

    //
    // Users
    //
    /**
     * Builds a user query using the supported ID, tenant, account, group, and text filters.
     * Non-superadmins are restricted to users in their current tenant and cannot query the
     * superadmin account.
     *
     * @param filterParams user filter values
     * @return matching user criteria
     */
    @CompileDynamic
    private DetachedCriteria<TUser> buildQueryUser(Map filterParams) {
        def query = TUser.where {}

        if (filterParams.containsKey('id')) query = query.where { id == filterParams.id }
        if (filterParams.containsKey('username')) query = query.where { username == filterParams.username }
        if (filterParams.containsKey('tenantId')) query = query.where { tenant.tenantId == filterParams.tenantId }
        if (filterParams.containsKey('tenant')) query = query.where { tenant.id == filterParams.tenant }
        if (filterParams.containsKey('apiKey')) query = query.where { apiKey == filterParams.apiKey }
        if (filterParams.containsKey('physicalId')) query = query.where { physicalId == filterParams.physicalId }
        if (filterParams.containsKey('deletable')) query = query.where { deletable == filterParams.deletable }
        if (filterParams.containsKey('enabled')) query = query.where { enabled == filterParams.enabled }

        if (filterParams.groups) {
            List<Long> groupIds = (filterParams.groups as List).collect { it as Long }
            def memberships = TUserRoleGroup.where { roleGroup.id in groupIds }.property('user')
            query = query.where { id in memberships }
        }

        if (filterParams.find) {
            query = query.where {
                true
                    || apiKey =~ "%${filterParams.find}%"
                    || physicalId =~ "%${filterParams.find}%"
                    || username =~ "%${filterParams.find}%"
                    || firstname =~ "%${filterParams.find}%"
                    || lastname =~ "%${filterParams.find}%"
            }
        }

        return query
    }

    /**
     * Returns fetch options that eagerly load the user tenant, default group, and authentication identities.
     *
     * @return fetch options for a complete user record
     */
    private Map getFetchAll() {
        // Add any relationship here (Eg. references to other DomainObjects or hasMany)
        return [
            tenant                  : 'join',
            defaultGroup            : 'join',
            authenticationIdentities: 'join',
        ]
    }

    /**
     * Returns fetch options for user list queries, including tenant, default group, and identities.
     *
     * @return user list fetch options
     */
    private Map getFetch() {
        // Includes hasMany relationships for paginated user lists.
        return [
            tenant                  : 'join',
            defaultGroup            : 'join',
            authenticationIdentities: 'join',
        ]
    }

    /**
     * Finds a user by persistent identifier.
     *
     * @param id user identifier
     * @return matching user, or {@code null} if none exists
     */
    TUser getUser(Serializable id) {
        def query = TUser.where { id == id }
        return query.get(fetch: fetchAll) as TUser
    }

    /**
     * Finds a user by username in the current tenant, using the default tenant for the superadmin.
     *
     * @param username username to find
     * @return matching user, or {@code null} if none exists
     */
    @CurrentTenant
    TUser getUserByUsername(String username) {
        String tenantId = username?.equalsIgnoreCase(USERNAME_SUPERADMIN)
            ? tenantService.defaultTenantId
            : tenantService.currentTenantId

        return getUserByTenantIdAndUsername(tenantId, username)
    }

    /**
     * Finds a user by tenant ID and username.
     *
     * @param tenantId tenant identifier
     * @param username username to find
     * @return matching user, or {@code null} if none exists
     */
    @CompileDynamic
    TUser getUserByTenantIdAndUsername(String tenantId, String username) {
        String tenantIdFilter = tenantId
        String usernameFilter = username
        def query = TUser.where { tenant.tenantId == tenantIdFilter && username == usernameFilter }
        return query.get(fetch: fetchAll) as TUser
    }

    /**
     * Finds a user by physical identifier.
     *
     * @param physicalId physical identifier to find
     * @return matching user, or {@code null} if none exists
     */
    TUser getUserByPhysicalId(String physicalId) {
        def query = TUser.where { physicalId == physicalId }
        return query.get(fetch: fetchAll) as TUser
    }

    /**
     * Finds a user by API key.
     *
     * @param apiKey API key to find
     * @return matching user, or {@code null} if none exists
     */
    TUser getUserByApiKey(String apiKey) {
        def query = TUser.where { apiKey == apiKey }
        return query.get(fetch: fetchAll) as TUser
    }

    /**
     * Resolves the user identified by the {@code X-Auth-Token} request header and updates
     * the user's API key last-access time.
     *
     * @param request HTTP request containing the authentication header
     * @return matching user, or {@code null} if the header is absent or invalid
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    TUser getUserByXAuthToken(HttpServletRequest request) {
        String apiKey = request.getHeader('X-Auth-Token')
        if (!apiKey) {
            return null
        }

        TUser user = getUserByApiKey(apiKey)
        if (user) {
            user.apiKeyLastAccess = LocalDateTime.now()
            user.save(flush: true, failOnError: true)
        }

        return user
    }

    /**
     * Returns the superadmin account from the default tenant.
     *
     * @return superadmin user, or {@code null} if it does not exist
     */
    TUser getSuperAdminUser() {
        return getUserByTenantIdAndUsername(tenantService.defaultTenantId, USERNAME_SUPERADMIN)
    }

    /**
     * Returns the admin account from the current tenant.
     *
     * @return current tenant admin, or {@code null} if it does not exist
     */
    TUser getAdminUser() {
        String tenantId = tenantService.currentTenantId
        return getUserByTenantIdAndUsername(tenantId, USERNAME_ADMIN)
    }

    /**
     * Lists users matching the filters, including nondeletable accounts, sorted by last name by default.
     *
     * @param filterParams user filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching users
     */
    List<TUser> listAllUser(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = 'lastname'
        fetchParams.fetch = fetch
        def query = buildQueryUser(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Counts users matching the supplied filters, including nondeletable accounts.
     *
     * @param filterParams user filters
     * @return number of matching users
     */
    Number countAllUser(Map filterParams = [:]) {
        def query = buildQueryUser(filterParams)
        return query.count()
    }

    /**
     * Lists deletable users matching the supplied filters.
     *
     * @param filterParams user filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching deletable users
     */
    List<TUser> listUser(Map filterParams = [:], Map fetchParams = [:]) {
        filterParams.deletable = true
        return listAllUser(filterParams, fetchParams)
    }

    /**
     * Counts deletable users matching the supplied filters.
     *
     * @param filterParams user filters
     * @return number of matching deletable users
     */
    Number countUser(Map filterParams = [:]) {
        filterParams.deletable = true
        return countAllUser(filterParams)
    }

    /**
     * Lists usernames for users matching the supplied filters, including nondeletable accounts.
     *
     * @param filterParams user filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching usernames
     */
    List<String> listAllUsername(Map filterParams = [:], Map fetchParams = [:]) {
        return listAllUser(filterParams, fetchParams).username
    }

    /**
     * Lists usernames for deletable users matching the supplied filters.
     *
     * @param filterParams user filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching usernames
     */
    List<String> listUsername(Map filterParams = [:], Map fetchParams = [:]) {
        filterParams.deletable = true
        return listAllUser(filterParams, fetchParams).username
    }


    /**
     * Encodes the password to be safely persisted on the database
     * @param password the password to encode
     * @return the encoded password
     */
    private String encodePassword(String password) {
        return springSecurityService?.passwordEncoder ? springSecurityService.encodePassword(password) : password
    }

    /**
     * Generates a secure user password
     * @return the password
     */
    String generatePassword() {
        return StringUtils.generateRandomToken()
    }

    /**
     * Generates an API-KEY
     * @return the API-KEY
     */
    String generateApiKey() {
        return UUID.randomUUID().toString().toUpperCase()
    }

    /**
     * Creates a user in the specified tenant and assigns the standard user group plus any requested groups.
     * Missing profile and preference values use tenant or application defaults; the {@code failOnError}
     * option defaults to {@code false}.
     *
     * @param args user properties and options, including the required {@code tenantId}, username,
     *             optional password and profile fields, group names, default group, and preferences
     * @return the new user, or a user instance containing validation errors if creation fails
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CompileDynamic
    @Requires({ args.tenantId })
    TUser createUser(Map args) {
        if (args.failOnError == null) args.failOnError = false

        List<String> groups = [GROUP_USERS]
        if (args.admin) groups.add(GROUP_ADMINS)
        if (args.username != USERNAME_SUPERADMIN && EnvUtils.isDevelopment()) {
            groups.add(GROUP_DEVELOPERS)
        }
        if (args.groups) {
            groups.addAll(args.groups as List)
        }
        groups.unique()

        String defaultGroup = args.defaultGroup
        if (!defaultGroup && groups.size() > 0) {
            defaultGroup = groups[0]
        }

        TTenant tenant = tenantService.getByTenantId(args.tenantId as String)
        TUser user
        tenantService.withTenant(tenant.tenantId) {
            user = createUserInTenant(args, tenant, groups, defaultGroup)
        }
        return user
    }

    /**
     * Creates a tenant user and assigns its groups, applying tenant defaults and reporting validation errors.
     *
     * @param args user properties and preferences
     * @param tenant tenant in which to create the user
     * @param groups group names to assign
     * @param defaultGroup default group name, if any
     * @return created user or a user instance containing validation errors
     */
    @Transactional
    @CompileDynamic
    private TUser createUserInTenant(Map args, TTenant tenant, List<String> groups, String defaultGroup) {
        log.info "'${tenant.tenantId.toUpperCase()}' TENANT - Creating user '${args.username}' in groups ${groups} (default '${defaultGroup}')"
        TAuthenticationProvider localProvider = authenticationProviderService.getByTenantIdAndProviderType(tenant.tenantId, AuthenticationProviderType.LOCAL)
        TAuthenticationProvider rememberMeProvider = authenticationProviderService.getByTenantIdAndProviderType(tenant.tenantId, AuthenticationProviderType.REMEMBERME)

        if (args.username == USERNAME_SUPERADMIN && tenant.tenantId != tenantService.defaultTenantId) {
            TUser user = new TUser(tenant: tenant, username: args.username as String)
            user.errors.rejectValue('username', 'user.username.superadmin.reserved')
            return user
        }

        TUser user = TUser.findByTenantAndUsername(tenant, args.username as String)
        if (user) {
            log.warn "'${tenant.tenantId.toUpperCase()}' TENANT - User '${args.username}' already exists, skipping user creation."
            user.errors.rejectValue('username', 'user.username.already.exists', [args.username] as Object[], 'user.username.already.exists')
            return user
        }

        if (args.fontSize == null) {
            args.fontSize = tenantPropertyService.getNumber('FONT_SIZE') as Integer ?: 14
        }
        if (args.mobileFontSize == null) {
            args.mobileFontSize = tenantPropertyService.getNumber('MOBILE_FONT_SIZE') as Integer ?: 16
        }
        validateFontSizes(args)

        user = new TUser(
            tenant: tenant,
            apiKey: args.apiKey,
            physicalId: args.physicalId,
            deletable: args.deletable == null ? true : args.deletable,
            username: args.username,
            password: args.password ? encodePassword((String) args.password) : null,
            enabled: args.enabled == null ? true : args.enabled,
            firstname: args.firstname,
            lastname: args.lastname,
            email: args.email,
            telephone: args.telephone,
            language: args.language ?: tenantService.getDefaultLanguage() ?: 'en',
            decimalFormat: args.decimalFormat ?: PrettyPrinterDecimalFormat.ISO_COM,
            prefixedUnit: args.prefixedUnit == null ? false : args.prefixedUnit,
            symbolicCurrency: args.symbolicCurrency == null ? true : args.symbolicCurrency,
            symbolicQuantity: args.symbolicQuantity == null ? true : args.symbolicQuantity,
            invertedMonth: args.invertedMonth == null ? false : args.invertedMonth,
            twelveHours: args.twelveHours == null ? false : args.twelveHours,
            firstDaySunday: args.firstDaySunday == null ? false : args.firstDaySunday,
            canChangePassword: args.canChangePassword == null ? localProvider?.canChangePassword : args.canChangePassword as Boolean,
            sessionDuration: args.sessionDuration as Integer ?: localProvider?.sessionDuration,
            rememberMeDuration: args.rememberMeDuration as Integer ?: rememberMeProvider?.rememberMeDuration,
            closeOtherSessions: args.closeOtherSessions == null ? false : args.closeOtherSessions as Boolean,
            fontSize: args.fontSize,
            mobileFontSize: args.mobileFontSize,
            guiStyle: args.guiStyle ?: tenantPropertyService.getString('GUI_STYLE') ?: GuiStyle.ROUNDED,
            animations: args.animations as Boolean ?: true,
            defaultGroup: defaultGroup ? TRoleGroup.findByTenantAndName(tenant, defaultGroup) : null,
            note: args.note,
        )
        user.save(flush: true, failOnError: args.failOnError)

        if (user.hasErrors()) {
            log.error "'${tenant.tenantId.toUpperCase()}' TENANT - Error creating user '${args.username}' initialised as: ${args}"
            log.error user.errors.toString()
            return user
        }

        // Sets the groups
        for (groupName in groups) {
            TRoleGroup roleGroup = TRoleGroup.findByTenantAndName(tenant, groupName)
            if (roleGroup) {
                TUserRoleGroup.create(user, roleGroup)
            } else {
                log.error "'${tenant.tenantId.toUpperCase()}' TENANT - Error assigning group '${groupName}' to user '${args.username}', group not found!"
            }
        }

        return user
    }

    /**
     * Creates a nondeletable system user, generating a random password when one is not supplied and
     * an API key for users other than the superadmin.
     *
     * @param args user properties, including required tenant ID and username; the password and API key
     *             may be generated automatically
     * @return created system user, or a user instance containing validation errors
     */
    @Requires({ args.tenantId && args.username })
    TUser createSystemUser(Map args) {
        args.deletable = false
        if (!args.password) args.password = StringUtils.generateRandomToken(32)
        if (args.username != USERNAME_SUPERADMIN) args.apiKey = generateApiKey()
        createUser(args)
    }

    /**
     * Updates a user and its group memberships. The user's password is encoded when supplied,
     * and omitted passwords are left unchanged.
     *
     * @param args user ID and updated user properties, including optional group names and admin status
     * @return updated user
     * @throws ElementsException if the user does not exist
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CompileDynamic
    @Requires({ args.id })
    TUser updateUserAndGroups(Map args) {
        if (args.failOnError == null) args.failOnError = false

        TUser user = getUser(args.id)
        if (!user) {
            throw new ElementsException("User '${args.id}' not found.")
        }

        if (args.password) {
            args.password = encodePassword((String) args.password)
        } else {
            args.remove('password')
        }

        if (args.username != USERNAME_SUPERADMIN) {
            args.defaultGroup = TRoleGroup.findByTenantAndName(user.tenant, args.defaultGroup)
        } else {
            args.defaultGroup = TRoleGroup.findByTenantAndName(tenantService.defaultTenant, GROUP_SUPERADMINS)
        }

        validateFontSizes(args)

        user.properties = args
        user.save(flush: true, failOnError: args.failOnError)

        Boolean isSuperAdmin = user.username == USERNAME_SUPERADMIN
        if (!user.hasErrors() && !isSuperAdmin) {
            // Sets the groups
            List groups = args.groups ?: []
            TUserRoleGroup.removeAll(user)

            groups.add(GROUP_USERS)
            if (args.admin) {
                groups.add(GROUP_ADMINS)
            }

            for (groupName in groups) {
                TRoleGroup roleGroup = TRoleGroup.findByTenantAndName(user.tenant, groupName)
                if (roleGroup) {
                    TUserRoleGroup.create(user, roleGroup)
                }
            }
        }

        return user
    }

    /**
     * Updates user properties without changing group memberships. A supplied password is encoded;
     * an omitted password is left unchanged.
     *
     * @param args user ID and properties to update
     * @return updated user
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CompileDynamic
    @Requires({ args.id || (args.tenantId && args.username) })
    TUser updateUser(Map args) {
        if (args.failOnError == null) args.failOnError = false

        if (args.password) {
            args.password = encodePassword((String) args.password)
        } else {
            args.remove('password')
        }

        validateFontSizes(args)

        TUser user = args.id
            ? getUser(args.id)
            : getUserByTenantIdAndUsername(args.tenantId, args.username)
        user.properties = args
        user.save(flush: true, failOnError: args.failOnError)

        return user
    }

    /**
     * Clamps provided desktop and mobile font sizes to the supported ranges.
     *
     * @param args user properties map whose font size values may be adjusted
     */
    private void validateFontSizes(Map args) {
        if (args.fontSize != null) {
            args.fontSize = Math.max(12, Math.min(42, args.fontSize as Integer))
        }
        if (args.mobileFontSize != null) {
            args.mobileFontSize = Math.max(14, Math.min(42, args.mobileFontSize as Integer))
        }
    }

    /**
     * Changes a user's username within a tenant.
     *
     * @param tenantId tenant identifier
     * @param oldUsername existing username
     * @param newUsername replacement username
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Requires({ tenantId && oldUsername && newUsername })
    void changeUsername(String tenantId, String oldUsername, String newUsername) {
        TUser user = getUserByTenantIdAndUsername(tenantId, oldUsername)
        user.username = newUsername
        user.save(flush: true, failOnError: true)
    }

    /**
     * Deletes a user and removes its group memberships.
     *
     * @param id identifier of the user to delete
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void deleteUser(Serializable id) {
        TUser user = getUser(id)
        TUserRoleGroup.removeAll(user)
        user.delete(flush: true)
    }

    /**
     * Deletes a user identified by tenant ID and username and removes its group memberships.
     *
     * @param tenantId tenant containing the user
     * @param username username of the user to delete
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void deleteUserByTenantIdAndUsername(String tenantId, String username) {
        TUser user = getUserByTenantIdAndUsername(tenantId, username)
        if (user) {
            deleteUser(user.id)
        }
    }

    /**
     * Builds a role group query while excluding the built-in superadmin and admin groups.
     * Non-superadmins are restricted to the current tenant.
     *
     * @param filterParams group filter values, including optional ID, tenant, name, deletable,
     *                     and hideUsers filters
     * @return matching role group criteria
     */
    @CompileDynamic
    private DetachedCriteria<TRoleGroup> buildQueryGroup(Map filterParams) {
        def query = TRoleGroup.where {
            name != GROUP_SUPERADMINS && name != GROUP_ADMINS
        }

        if (filterParams.hideUsers) query = query.where { name != GROUP_USERS }
        if (filterParams.containsKey('id')) query = query.where { id == filterParams.id }
        if (filterParams.containsKey('name')) query = query.where { name =~ "%${filterParams.name}%" }
        if (filterParams.containsKey('tenantId')) query = query.where { tenant.tenantId == filterParams.tenantId }
        if (filterParams.containsKey('tenant')) query = query.where { tenant.id == filterParams.tenant }
        if (filterParams.containsKey('deletable')) query = query.where { deletable == filterParams.deletable }

        return query
    }

    /**
     * Finds an eligible role group by ID.
     *
     * @param id group identifier
     * @return matching group, or {@code null} if none exists
     */
    TRoleGroup getGroup(Serializable id) {
        def query = buildQueryGroup(id: id)
        return query.get()
    }

    /**
     * Finds an eligible role group by name.
     *
     * @param name group name
     * @return matching group, or {@code null} if none exists
     */
    @CurrentTenant
    TRoleGroup getGroupByName(String name) {
        String tenantId = tenantService.currentTenantId
        return getGroupByTenantIdAndName(tenantId, name)
    }

    /**
     * Finds a role group by tenant ID and name.
     *
     * @param tenantId tenant identifier
     * @param name group name
     * @return matching group, or {@code null} if none exists
     */
    @CompileDynamic
    TRoleGroup getGroupByTenantIdAndName(String tenantId, String name) {
        String tenantIdFilter = tenantId
        String nameFilter = name
        def query = TRoleGroup.where { tenant.tenantId == tenantIdFilter && name == nameFilter }
        return query.list(max: 1).find() as TRoleGroup
    }

    /**
     * Lists deletable groups matching the supplied filters.
     *
     * @param filterParams group filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching deletable groups
     */
    List<TRoleGroup> listGroup(Map filterParams = [:], Map fetchParams = [:]) {
        filterParams.deletable = true
        return listAllGroup(filterParams, fetchParams)
    }

    /**
     * Lists groups matching the supplied filters, including nondeletable groups.
     * Results are sorted by name by default.
     *
     * @param filterParams group filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching groups
     */
    List<TRoleGroup> listAllGroup(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = 'name'
        def query = buildQueryGroup(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Counts deletable groups matching the supplied filters.
     *
     * @param filterParams group filters
     * @return number of matching deletable groups
     */
    Number countGroup(Map filterParams = [:]) {
        filterParams.deletable = true
        return countAllGroup(filterParams)
    }

    /**
     * Counts groups matching the supplied filters, including nondeletable groups.
     *
     * @param filterParams group filters
     * @return number of matching groups
     */
    Number countAllGroup(Map filterParams = [:]) {
        def query = buildQueryGroup(filterParams)
        return query.count()
    }

    /**
     * Lists names of deletable groups matching the supplied filters.
     *
     * @param filterParams group filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching group names
     */
    List<String> listGroupName(Map filterParams = [:], Map fetchParams = [:]) {
        return listGroup(filterParams, fetchParams)*.name
    }

    /**
     * Creates a group or updates the authorities of an existing group with the same name and tenant.
     * Reserved built-in group names are rejected unless {@code ignoreGroupNameCollisions} is set.
     *
     * @param args group properties, including required {@code tenantId}, name, optional authorities,
     *             landing page, deletable flag, and {@code failOnError}
     * @return created or existing group, or a group containing validation errors for reserved names
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CompileDynamic
    @Requires({ args.tenantId })
    TRoleGroup createGroup(Map args) {
        if (args.failOnError == null) args.failOnError = false

        String groupName = (args.name as String).toUpperCase()
        if (!args.ignoreGroupNameCollisions && groupName in [GROUP_SUPERADMINS, GROUP_DEVELOPERS, GROUP_ADMINS, GROUP_USERS]) {
            if (args.failOnError) {
                throw new Exception("Group name '${groupName}' is reserved and not available.")
            } else {
                TRoleGroup obj = new TRoleGroup()
                obj.errors.rejectValue('name', 'user.group.name.reserved')
                return obj
            }
        }

        List authorities = (List) args.authorities ?: []
        if (authorities in String) authorities = [authorities]
        Boolean deletable = args.deletable == null ? true : args.deletable
        String landingPage = args.landingPage ?: null

        TTenant tenant = tenantService.getByTenantId(args.tenantId)
        TRoleGroup roleGroup = getGroupByTenantIdAndName(args.tenantId, groupName)
        if (!roleGroup) {
            log.info "'${tenant.tenantId.toUpperCase()}' TENANT - Creating group '${groupName}' with authorities: ${authorities}"
            roleGroup = new TRoleGroup(
                tenant: tenant,
                name: groupName,
                deletable: deletable,
                landingPage: landingPage,
            )
            roleGroup.save(flush: true, failOnError: args.failOnError)
        } else {
            log.info "'${tenant.tenantId} tenant' - Updating group '${groupName}' with authorities: ${authorities}"
        }

        for (authority in authorities) {
            TRole role = createAuthorityInCurrentTransaction((String) authority)
            role.save(flush: true, failOnError: args.failOnError)
            TRoleGroupRole roleGroupRole = TRoleGroupRole.findByRoleGroupAndRole(roleGroup, role)
            if (!roleGroupRole) {
                TRoleGroupRole newRoleGroupRole = new TRoleGroupRole(
                    roleGroup: roleGroup,
                    role: role,
                )
                newRoleGroupRole.save(flush: true, failOnError: args.failOnError)
            }
        }

        return roleGroup
    }

    /**
     * Updates a group and, when supplied, replaces its authorities.
     *
     * @param args group ID or tenant ID and name, with any group properties and optional authorities
     * @return updated group
     * @throws ElementsException if the group cannot be found
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CompileDynamic
    @Requires({ args.id || (args.tenantId && args.name) })
    TRoleGroup updateGroup(Map args) {
        if (args.failOnError == null) args.failOnError = false

        List authorities = (List) args.authorities ?: []
        if (authorities in String) authorities = [authorities]

        String groupName = (args.name as String).toUpperCase()
        TRoleGroup roleGroup = args.id
            ? getGroup(args.id)
            : getGroupByTenantIdAndName(args.tenantId, groupName)
        if (!roleGroup) {
            throw new ElementsException("Group '${args.id}' not found!")
        }

        if (args.authorities != null) {
            TRoleGroupRole.removeAll(roleGroup)

            for (authority in authorities) {
                TRole role = TRole.findByAuthority(authority)
                if (!role) role = new TRole(authority: authority).save(flush: true, failOnError: true)
                new TRoleGroupRole(roleGroup: roleGroup, role: role).save(flush: true, failOnError: true)
            }
        }

        roleGroup.properties = args
        roleGroup.save(flush: true, failOnError: args.failOnError)

        return roleGroup
    }

    /**
     * Deletes a role group and removes its authority associations.
     *
     * @param id group identifier
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @CompileDynamic
    void deleteGroup(Serializable id) {
        TRoleGroup roleGroup = TRoleGroup.get(id)

        log.info "Deleting group '${roleGroup}' with authorities ${roleGroup.authorities}"

        TRoleGroupRole.removeAll(roleGroup)
        roleGroup.delete(flush: true)
    }

    /**
     * Deletes a role group identified by tenant ID and name and removes its authority associations.
     *
     * @param tenantId tenant containing the group
     * @param name group name
     */
    void deleteGroupByTenantIdAndName(String tenantId, String name) {
        TRoleGroup roleGroup = getGroupByTenantIdAndName(tenantId, name)
        if (roleGroup) {
            deleteGroup(roleGroup.id)
        }
    }

    /**
     * Finds or creates an authority and updates the security role hierarchy when a new one is added.
     *
     * @param authority authority name to find or create
     * @return existing or newly created authority
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    TRole createAuthority(String authority) {
        return createAuthorityInCurrentTransaction(authority)
    }

    @CompileDynamic
    private TRole createAuthorityInCurrentTransaction(String authority) {
        TRole role = TRole.findByAuthority(authority)
        if (role) {
            return role
        }

        log.info "Creating authority '$authority'"

        // Role does not exist we create it
        TRole newRole = new TRole(authority: authority).save(flush: true, failOnError: true)

        // Set ROLE_SUPERADMIN > ROLE_ADMIN > AUTHORITY so to avoid giving
        // SUPERADMIN and ADMIN permissions to each controller
        // ATTENTION: Modify the code below only if you know what you are doing
        if (newRole.authority !in [ROLE_SUPERADMIN, ROLE_ADMIN, ROLE_DEVELOPER]) {
            new TRoleHierarchyEntry(entry: "${ROLE_ADMIN} > " + newRole.authority).save(flush: true, failOnError: true)

        } else if (newRole.authority == ROLE_ADMIN) {
            new TRoleHierarchyEntry(entry: "${ROLE_SUPERADMIN} > ${ROLE_ADMIN}").save(flush: true, failOnError: true)

        } else if (newRole.authority == ROLE_DEVELOPER) {
            new TRoleHierarchyEntry(entry: "${ROLE_SUPERADMIN} > ${ROLE_DEVELOPER}").save(flush: true, failOnError: true)
        }

        springSecurityService.reloadDBRoleHierarchy()

        newRole.save(flush: true, failOnError: true)
        return newRole
    }

    /**
     * Lists configured authorities, excluding the superadmin, admin, and user roles.
     *
     * @return authority names available to assign
     */
    @CompileDynamic
    List<String> listAuthority() {
        List<String> results = []
        for (role in TRole.findAll()) {
            if (role.authority != ROLE_SUPERADMIN &&
                role.authority != ROLE_ADMIN &&
                role.authority != ROLE_USER)
                results.add(role.authority)
        }
        return results
    }

}
