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
package goowee.tenant

import goowee.GooweeGrailsPlugin
import goowee.application.ApplicationPropertyService
import goowee.application.GooweeApplication
import goowee.application.TApplicationInstall
import goowee.commons.utils.FileUtils
import goowee.database.ConnectionSourceService
import goowee.security.TRoleGroup
import goowee.security.TRoleGroupRole
import goowee.security.TUser
import goowee.security.TUserRoleGroup
import goowee.utils.ResourceUtils
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.multitenancy.Tenants
import grails.gorm.multitenancy.WithoutTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import jakarta.servlet.http.HttpServletRequest
import org.grails.datastore.mapping.core.connections.ConnectionSource
import org.grails.datastore.mapping.multitenancy.exceptions.TenantException
import org.springframework.transaction.annotation.Propagation

/**
 * Creates and manages tenants, resolves tenant context, and runs tenant lifecycle operations.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@WithoutTenant
@CompileStatic
class TenantService {

    GooweeApplication gooweeApplication
    ConnectionSourceService connectionSourceService
    ApplicationPropertyService applicationPropertyService

    /**
     * Creates the default tenant using the application's default connection source.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void install() {
        create(
            tenantId: defaultTenantId,
            description: 'Default Tenant',
            deletable: false,
            failOnError: true,
            connectionSource: connectionSourceService.default,
        )
    }

    /**
     * Initializes a tenant's language properties from the application defaults when they are missing.
     * Existing tenant values are preserved across application restarts and newly discovered languages.
     */
    @CurrentTenant
    void initializeTenantLanguages() {
        String tenantId = currentTenantId
        String prefix = tenantId.toUpperCase() + '_TENANT_LANGUAGE_'
        String availableName = prefix + 'AVAILABLE'
        String defaultName = prefix + 'DEFAULT'

        if (!applicationPropertyService.getString(availableName, true)) {
            applicationPropertyService.setString(availableName, applicationPropertyService.getString('LANGUAGE_AVAILABLE', true))
        }
        if (!applicationPropertyService.getString(defaultName, true)) {
            applicationPropertyService.setString(defaultName, applicationPropertyService.getString('LANGUAGE_DEFAULT', true))
        }
    }

    /**
     * Returns the current tenant's default language, initializing it from the application default if needed.
     *
     * @return configured default language
     */
    @CurrentTenant
    String getDefaultLanguage() {
        initializeTenantLanguages()
        String tenantId = currentTenantId
        return applicationPropertyService.getString(tenantId.toUpperCase() + '_TENANT_LANGUAGE_DEFAULT', true)
    }

    /**
     * Returns the languages available to the current tenant from its application property.
     *
     * @return languages available to the current tenant
     */
    @CurrentTenant
    List<String> getAvailableLanguages() {
        initializeTenantLanguages()
        String applicationPropertyName = currentTenantId.toUpperCase() + '_TENANT_LANGUAGE_AVAILABLE'
        String available = applicationPropertyService.getString(applicationPropertyName, true)

        List<String> languages = []
        for (String language in available.split(',')) {
            String trimmedLanguage = language.trim()
            if (trimmedLanguage) languages.add(trimmedLanguage)
        }

        return languages
    }

    /**
     * Returns the private directory configured for the current tenant.
     *
     * @return current tenant's private directory
     */
    @CurrentTenant
    String getCurrentTenantPrivateDir() {
        String tenantIdUpper = currentTenantId.toUpperCase()
        return applicationPropertyService.getDirectory(tenantIdUpper + '_TENANT_PRIVATE_DIR')
    }

    /**
     * Returns the public directory configured for the current tenant.
     *
     * @return current tenant's public directory
     */
    @CurrentTenant
    String getCurrentTenantPublicDir() {
        String tenantIdUpper = currentTenantId.toUpperCase()
        return applicationPropertyService.getDirectory(tenantIdUpper + '_TENANT_PUBLIC_DIR')
    }

    /**
     * Returns the private directory configured for a tenant.
     *
     * @param tenantId tenant identifier
     * @return tenant's private directory
     */
    String getTenantPrivateDir(String tenantId) {
        String tenantIdUpper = tenantId.toUpperCase()
        return applicationPropertyService.getDirectory(tenantIdUpper + '_TENANT_PRIVATE_DIR')
    }

    /**
     * Returns the public directory configured for a tenant.
     *
     * @param tenantId tenant identifier
     * @return tenant's public directory
     */
    String getTenantPublicDir(String tenantId) {
        String tenantIdUpper = tenantId.toUpperCase()
        return applicationPropertyService.getDirectory(tenantIdUpper + '_TENANT_PUBLIC_DIR')
    }

    /**
     * Executes a closure once for every tenant, with that tenant selected as the current context.
     * The closure receives the tenant ID.
     *
     * @param closure code to execute for each tenant
     */
    void eachTenant(Closure closure) {
        List<TTenant> tenantList = list()
        for (tenant in tenantList) {
            withTenant(tenant.tenantId) {
                closure.call(tenant.tenantId)
            }
        }
    }

    /**
     * Executes a closure in the requested tenant context. If that context cannot be selected,
     * executes the closure in the default tenant context instead.
     *
     * @param tenantId tenant identifier to select
     * @param closure code to execute; receives the selected tenant ID
     */
    void withTenant(String tenantId, Closure closure) {
        try {
            Tenants.withId(tenantId) {
                closure.call(tenantId)
            }

        } catch (TenantException e) {
            log.warn "Cannot determine the tenant to execute for, executing for '${defaultTenantId}'."
            Tenants.withId(defaultTenantId) {
                closure.call(defaultTenantId)
            }
        }
    }

    /**
     * Returns the identifier used for the default tenant.
     *
     * @return default tenant identifier
     */
    static String getDefaultTenantId() {
        return ConnectionSource.DEFAULT
    }

    /**
     * Returns the default tenant record.
     *
     * @return default tenant, or {@code null} if it does not exist
     */
    TTenant getDefaultTenant() {
        return getByTenantId(ConnectionSource.DEFAULT)
    }

    /**
     * Returns the ID of the tenant currently selected by GORM. Intended for internal use.
     *
     * @return current tenant ID, or {@code null} if no tenant is selected
     */
    static String getCurrentTenantId() {
        return Tenants.currentId()
    }

    /**
     * Resolves the tenant record for the currently selected tenant ID. Intended for internal use.
     *
     * @return current tenant, or {@code null} if no matching tenant exists
     */
    TTenant getCurrentTenant() {
        return getByTenantId(currentTenantId)
    }

    /**
     * Finds a tenant by its persistent identifier.
     *
     * @param id tenant record identifier
     * @return matching tenant, or {@code null} if none exists
     */
    TTenant get(Serializable id) {
        return TTenant.get(id) as TTenant
    }

    /**
     * Finds a tenant by its tenant ID without requiring a current tenant context.
     *
     * @param tenantId tenant ID to find
     * @return matching tenant, or {@code null} if none exists
     */
    @CompileDynamic
    TTenant getByTenantId(String tenantId) {
        return TTenant.findByTenantId(tenantId)
    }

    /**
     * Finds a tenant by its host name without requiring a current tenant context.
     *
     * @param host request host name
     * @return matching tenant, or {@code null} if none exists
     */
    @CompileDynamic
    TTenant getByHost(String host) {
        return TTenant.findByHost(host)
    }

    /**
     * Resolves the tenant ID associated with an HTTP request host.
     *
     * @param request HTTP request to inspect
     * @return matching tenant ID, or {@code null} if the host is missing or unknown
     */
    @CompileDynamic
    String getTenantIdByRequest(HttpServletRequest request) {
        return getByRequest(request)?.tenantId
    }

    /**
     * Resolves the tenant associated with the {@code host} request header.
     *
     * @param request HTTP request to inspect
     * @return matching tenant, or {@code null} if the host is missing or unknown
     */
    @CompileDynamic
    TTenant getByRequest(HttpServletRequest request) {
        String host = request?.getHeader('host')
        return host ? getByHost(host) : null
    }

    /**
     * Builds a tenant query filtered by tenant ID and/or host.
     *
     * @param filterParams tenant filter values
     * @return matching tenant criteria
     */
    @CompileDynamic
    private DetachedCriteria<TTenant> buildQuery(Map filterParams) {
        def query = TTenant.where {}

        if (filterParams.containsKey('tenantId')) query = query.where { tenantId == filterParams.tenantId }
        if (filterParams.containsKey('host')) query = query.where { host == filterParams.host }

        return query
    }

    /**
     * Lists tenants matching the supplied filters, oldest first by default.
     *
     * @param filterParams tenant filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching tenants
     */
    List<TTenant> list(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = [dateCreated: 'asc']
        def query = buildQuery(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Counts tenants matching the supplied filters.
     *
     * @param filters tenant filters
     * @return number of matching tenants
     */
    Number count(Map filters = [:]) {
        def query = buildQuery(filters)
        return query.count()
    }

    /**
     * Creates a tenant, prepares its private and public directories, and connects its database source.
     * Tenant installation hooks are run separately through {@link #provision(String)}.
     *
     * @param args tenant and connection source properties; {@code deletable} defaults to {@code true}
     * @return created tenant, including validation errors if creation fails
     */
    @Transactional
    TTenant create(Map args) {
        String tenantId = args.tenantId as String
        TTenant existingTenant = tenantId ? getByTenantId(tenantId) : null
        if (existingTenant) {
            return existingTenant
        }

        if (args.deletable == null) args.deletable = true

        TTenant obj = new TTenant(args)
        if (obj.connectionSource.embedded == null) obj.connectionSource.embedded = false
        obj.connectionSource.tenant = true
        obj.connectionSource.readOnly = false
        if (obj.connectionSource.dbCreate == null) obj.connectionSource.dbCreate = 'update'
        obj.connectionSource.name = obj.tenantId
        obj.save(flush: true, failOnError: args.failOnError)

        if (!obj.hasErrors()) {
            log.info "Creating new tenant '${obj.tenantId}'..."

            String tenantIdUpper = obj.tenantId.toUpperCase()
            String root = applicationPropertyService.getDirectory('NEW_TENANT_DIR')

            String privateDir = "${root}${obj.tenantId}/private"
            applicationPropertyService.setDirectory(tenantIdUpper + '_TENANT_PRIVATE_DIR', privateDir)
            FileUtils.createDirectory(privateDir)
            ResourceUtils.extractDirectory('/deploy/private', privateDir)

            String publicDir = "${root}${obj.tenantId}/public"
            applicationPropertyService.setDirectory(tenantIdUpper + '_TENANT_PUBLIC_DIR', publicDir)
            FileUtils.createDirectory(publicDir)
            ResourceUtils.extractDirectory('/deploy/public', publicDir)

            applicationPropertyService.validateAll()

            ResourceUtils.extractDirectoryFromPlugin(
                GooweeGrailsPlugin,
                GooweeGrailsPlugin.NAME,
                '/brand',
                publicDir
            )

            if (obj.tenantId != defaultTenantId) { // Default tenant gets its 'dataSource' from application.yml
                log.info "'${obj.tenantId.toUpperCase()}' TENANT - Connecting to database..."
                connectionSourceService.connect(obj.connectionSource)
            }

            withTenant(tenantId) {
                initializeTenantLanguages()
            }
        }

        return obj
    }

    /**
     * Runs plugin and application tenant installation hooks for the specified tenant.
     *
     * @param tenantId tenant to provision
     */
    @Transactional
    void provision(String tenantId) {
        withTenant(tenantId) {
            provisionTenant(tenantId)
        }
    }

    /**
     * Runs plugin and application tenant installation hooks for every tenant.
     */
    @Transactional
    void provisionAllTenants() {
        eachTenant { String tenantId ->
            provisionTenant(tenantId)
        }
    }

    /**
     * Runs plugin and application tenant installation hooks in the selected tenant context.
     *
     * @param tenantId tenant to provision
     */
    @Transactional
    private void provisionTenant(String tenantId) {
        gooweeApplication.executeOnPluginTenantInstall(tenantId)
        gooweeApplication.executeOnTenantInstall(tenantId)
    }

    /**
     * Runs application update hooks for every tenant.
     */
    @Transactional
    void updateAllTenants() {
        eachTenant { String tenantId ->
            gooweeApplication.executeOnUpdate(tenantId)
        }
    }

    /**
     * Updates and persists a tenant record.
     *
     * @param args tenant ID and fields to update; {@code failOnError} defaults to {@code false}
     * @return updated tenant
     */
    @Transactional
    @CompileDynamic
    @Requires({ args.id })
    TTenant update(Map args) {
        if (args.failOnError == null) args.failOnError = false

        TTenant obj = get(args.id)
        obj.properties = args
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Deletes a tenant, its users and groups, its connection source, and its installation records.
     *
     * @param id tenant record identifier
     */
    @Transactional
    @CompileDynamic
    void delete(Serializable id) {
        TTenant tenant = TTenant.get(id)
        deleteTenantUsersAndGroups(tenant)
        tenant.delete(flush: true)
        tenant.connectionSource.delete(flush: true)

        DetachedCriteria<TApplicationInstall> applicationInstall = TApplicationInstall.where { tenantId == tenant.tenantId }
        applicationInstall.deleteAll()
    }

    /**
     * Removes the tenant's user-group memberships, users, group-authority links, and groups.
     *
     * @param tenant tenant whose users and groups should be removed
     */
    @Transactional
    @CompileDynamic
    private void deleteTenantUsersAndGroups(TTenant tenant) {
        List<TUserRoleGroup> userRoleGroups = TUserRoleGroup.where { user.tenant == tenant }.list()
        for (userRoleGroup in userRoleGroups) {
            userRoleGroup.delete(flush: true)
        }

        List<TUser> users = TUser.where { tenant == tenant }.list()
        for (user in users) {
            user.delete(flush: true)
        }

        List<TRoleGroupRole> roleGroupRoles = TRoleGroupRole.where { roleGroup.tenant == tenant }.list()
        for (roleGroupRole in roleGroupRoles) {
            roleGroupRole.delete(flush: true)
        }

        List<TRoleGroup> roleGroups = TRoleGroup.where { tenant == tenant }.list()
        for (roleGroup in roleGroups) {
            roleGroup.delete(flush: true)
        }
    }

}
