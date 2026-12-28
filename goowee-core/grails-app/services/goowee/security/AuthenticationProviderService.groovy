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
import goowee.tenant.TTenant
import goowee.tenant.TenantService
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import org.springframework.security.authentication.AuthenticationProvider

/**
 * Manages tenant-specific authentication providers and their runtime order.
 */
@Transactional(readOnly = true)
@CompileStatic
class AuthenticationProviderService implements WebRequestAware {

    TenantService tenantService

    /**
     * Installs the default authentication providers for a tenant, creating the tenant if needed.
     *
     * @param tenantId tenant identifier
     * @throws IllegalArgumentException if the tenant does not exist
     */
    @Transactional
    void tenantInstall(String tenantId) {
        TTenant tenant = tenantService.getByTenantId(tenantId)
        if (!tenant) throw new IllegalArgumentException("Tenant '${tenantId}' does not exist")
        installDefaults(tenant)
    }

    /**
     * Creates missing default providers and fills selected missing settings on existing providers.
     *
     * @param tenant tenant whose authentication providers are initialized
     */
    private void installDefaults(TTenant tenant) {
        List<Map> defaults = [
            [
                providerType      : AuthenticationProviderType.LOCAL,
                sequence          : 1,
                enabled           : true,
                sessionDuration   : 60, // 1 hour
                canChangePassword : true,
            ],
            [
                providerType: AuthenticationProviderType.PHYSICAL,
                sequence    : 2,
                enabled     : false,
            ],
            [
                providerType         : AuthenticationProviderType.LDAP,
                sequence             : 3,
                enabled              : false,
                server               : 'ldap://ldap.forumsys.com:389',
                managerDn            : 'cn=read-only-admin,dc=example,dc=com',
                managerPassword      : 'password',
                searchBase           : 'dc=example,dc=com',
                searchFilter         : '(uid={0})',
                searchSubtree        : true,
            ],
            [
                providerType         : AuthenticationProviderType.IBM,
                sequence             : 4,
                ibmSystemName        : 'https://pub400.com/',
                enabled              : false,
                ibmUseSsl            : true,
            ],
            [
                providerType              : AuthenticationProviderType.OIDC_GOOGLE,
                sequence                  : 5,
                enabled                   : false,
                discoveryUri              : 'https://accounts.google.com/.well-known/openid-configuration',
                redirectUri               : 'https://app.example.com/authentication/oidc/OIDC_GOOGLE',
                clientAuthenticationMethod: OidcAuthenticationMethod.CLIENT_SECRET_POST,
                scopes                    : 'openid email profile',
            ],
            [
                providerType              : AuthenticationProviderType.OIDC_MS_ENTRA,
                sequence                  : 6,
                enabled                   : false,
                discoveryUri              : 'https://login.microsoftonline.com/common/v2.0/.well-known/openid-configuration',
                redirectUri               : 'https://app.example.com/authentication/oidc/OIDC_MS_ENTRA',
                clientAuthenticationMethod: OidcAuthenticationMethod.CLIENT_SECRET_POST,
                scopes                    : 'openid email profile',
            ],
            [
                providerType              : AuthenticationProviderType.OIDC_SAP_IAS,
                sequence                  : 7,
                enabled                   : false,
                discoveryUri              : 'https://your-tenant.accounts.ondemand.com/.well-known/openid-configuration',
                redirectUri               : 'https://app.example.com/authentication/oidc/OIDC_SAP_IAS',
                clientAuthenticationMethod: OidcAuthenticationMethod.CLIENT_SECRET_BASIC,
                scopes                    : 'openid email profile',
            ],
            [
                providerType              : AuthenticationProviderType.OIDC_GENERIC,
                sequence                  : 8,
                enabled                   : false,
                redirectUri               : 'https://app.example.com/authentication/oidc/OIDC_GENERIC',
                clientAuthenticationMethod: OidcAuthenticationMethod.CLIENT_SECRET_BASIC,
                scopes                    : 'openid email profile',
            ],
            [
                providerType       : AuthenticationProviderType.REMEMBERME,
                sequence           : 99,
                enabled            : true,
                rememberMeDuration: 10080, // 7 days
            ],
        ] as List<Map>

        for (Map values in defaults) {
            AuthenticationProviderType providerType = values.providerType as AuthenticationProviderType
            TAuthenticationProvider provider = getByTenantIdAndProviderType(tenant.tenantId, providerType)

            if (!provider) {
                provider = create(values + [tenant: tenant, failOnError: true])

            } else {
                provider.sequence = values.sequence as Integer
                if (provider.providerType == AuthenticationProviderType.LDAP) {
                    String defaultServer = values.server as String
                    if (!provider.server?.trim() || provider.server == defaultServer) {
                        if (!provider.server?.trim()) provider.server = defaultServer
                        if (!provider.managerDn?.trim()) provider.managerDn = values.managerDn as String
                        if (!provider.managerPassword?.trim()) provider.managerPassword = values.managerPassword as String
                        if (!provider.searchBase?.trim()) provider.searchBase = values.searchBase as String
                        if ((!provider.searchFilter?.trim() || provider.searchFilter == '(sAMAccountName={0})') && values.searchFilter) {
                            provider.searchFilter = values.searchFilter as String
                        }
                        if (provider.searchSubtree == null) {
                            provider.searchSubtree = values.searchSubtree as Boolean
                        }
                    }
                }
                if (!provider.ibmSystemName && values.ibmSystemName) {
                    provider.ibmSystemName = values.ibmSystemName as String
                }
                if (!provider.discoveryUri && values.discoveryUri) {
                    provider.discoveryUri = values.discoveryUri as String
                }
                if (!provider.redirectUri?.trim() && values.redirectUri) {
                    provider.redirectUri = values.redirectUri as String
                }
                if (!provider.clientAuthenticationMethod && values.clientAuthenticationMethod) {
                    provider.clientAuthenticationMethod = values.clientAuthenticationMethod as OidcAuthenticationMethod
                }
                if (!provider.scopes?.trim() && values.scopes) {
                    provider.scopes = values.scopes as String
                }
                if (provider.sessionDuration == null && values.sessionDuration != null) {
                    provider.sessionDuration = values.sessionDuration as Integer
                }
                if (provider.canChangePassword == null && values.canChangePassword != null) {
                    provider.canChangePassword = values.canChangePassword as Boolean
                }
                if (provider.rememberMeDuration == null && values.rememberMeDuration != null) {
                    provider.rememberMeDuration = values.rememberMeDuration as Integer
                }
            }

            provider.save(flush: true, failOnError: true)
        }
    }

    /**
     * Builds a provider query filtered by any supplied {@code id}, {@code tenant},
     * {@code tenantId}, or {@code providerType} values.
     *
     * @param filterParams provider filter values
     * @return matching provider criteria
     */
    @CompileDynamic
    private DetachedCriteria<TAuthenticationProvider> buildQuery(Map filterParams = [:]) {
        DetachedCriteria<TAuthenticationProvider> query = TAuthenticationProvider.where {}

        if (filterParams.containsKey('id')) query = query.where { id == filterParams.id }
        if (filterParams.containsKey('tenant')) query = query.where { tenant.id == filterParams.tenant }
        if (filterParams.containsKey('tenantId')) query = query.where { tenant.tenantId == filterParams.tenantId }
        if (filterParams.containsKey('providerType')) query = query.where { providerType == filterParams.providerType }

        return query
    }

    /**
     * Returns fetch options that eagerly load a provider's tenant and authentication identities.
     *
     * @return fetch options for a complete provider record
     */
    private Map getFetchAll() {
        return [
            tenant                  : 'join',
            authenticationIdentities: 'join',
        ]
    }

    /**
     * Returns fetch options that eagerly load a provider's tenant.
     *
     * @return tenant fetch option
     */
    private Map getFetch() {
        return [tenant: 'join']
    }

    /**
     * Lists providers for the request or current tenant, sorted by sequence by default.
     *
     * @param filterParams provider filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching providers, or an empty list if no tenant can be resolved
     */
    List<TAuthenticationProvider> list(Map filterParams = [:], Map fetchParams = [:]) {
        TTenant tenant = getRequestOrCurrentTenant()
        if (!tenant) return []

        if (!fetchParams.sort) fetchParams.sort = [sequence: 'asc']
        if (!fetchParams.fetch) fetchParams.fetch = fetch

        DetachedCriteria<TAuthenticationProvider> query = buildQuery(filterParams + [tenantId: tenant.tenantId])
        return query.list(fetchParams)
    }

    /**
     * Lists providers across tenants, sorted by ID by default.
     *
     * @param filterParams provider filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching providers
     */
    List<TAuthenticationProvider> listAll(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = [id: 'asc']
        if (!fetchParams.fetch) fetchParams.fetch = fetch

        DetachedCriteria<TAuthenticationProvider> query = buildQuery(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Finds a provider by ID, loading its tenant and authentication identities.
     *
     * @param id provider identifier
     * @return the matching provider, or {@code null} if none exists
     */
    TAuthenticationProvider get(Serializable id) {
        return buildQuery(id: id).get(fetch: fetchAll)
    }

    /**
     * Finds a provider by ID only if it belongs to the request or current tenant.
     *
     * @param id provider identifier
     * @return the matching provider, or {@code null} if none exists
     */
    TAuthenticationProvider getForCurrentTenant(Serializable id) {
        TTenant tenant = getRequestOrCurrentTenant()
        return buildQuery(id: id, tenantId: tenant?.tenantId).get(fetch: fetchAll)
    }

    /**
     * Finds a provider by type for the request or current tenant.
     *
     * @param providerType authentication provider type
     * @return the matching provider, or {@code null} if none exists
     */
    TAuthenticationProvider getByProviderTypeForCurrentTenant(AuthenticationProviderType providerType) {
        TTenant tenant = getRequestOrCurrentTenant()
        return getByTenantIdAndProviderType(tenant.tenantId, providerType)
    }

    /**
     * Finds a provider by tenant ID and provider type.
     *
     * @param tenantId tenant identifier
     * @param providerType authentication provider type
     * @return the matching provider, or {@code null} if the tenant or provider is missing
     */
    @CompileDynamic
    TAuthenticationProvider getByTenantIdAndProviderType(String tenantId, AuthenticationProviderType providerType) {
        // Do not replace the code below wuth a call to buildQuery(), it does not work
        // Eventually come back here after upgrading Grails to see if this is related to the following issue.
        // See: https://github.com/apache/grails-core/issues/16801#event-35107216633
        TTenant tenant = tenantService.getByTenantId(tenantId)
        if (!tenant) return null
        return TAuthenticationProvider.findByTenantAndProviderType(tenant, providerType)
    }

    /**
     * Resolves the enabled Spring Security authentication provider beans in tenant sequence order.
     *
     * @param beans application beans indexed by bean name
     * @return enabled provider beans implementing {@link AuthenticationProvider}
     */
    List<AuthenticationProvider> getEnabledProviders(Map<String, ?> beans) {
        List<AuthenticationProvider> providers = []
        for (TAuthenticationProvider provider in list()) {
            if (!provider.enabled) continue

            Object bean = beans[provider.providerType.authenticationProviderBeanName]
            if (bean instanceof AuthenticationProvider) {
                providers.add((AuthenticationProvider) bean)
            }
        }
        return providers
    }

    /**
     * Creates and persists an authentication provider.
     *
     * @param args provider properties; {@code failOnError} defaults to {@code false}
     * @return the created provider
     */
    @Transactional
    TAuthenticationProvider create(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TAuthenticationProvider obj = new TAuthenticationProvider(args)
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Updates mutable provider properties and persists the provider.
     * Provider type, tenant, sequence, and identity associations are not updated; omitted
     * credentials are preserved, and local authentication providers remain enabled.
     *
     * @param args provider ID and updated properties; {@code failOnError} defaults to {@code false}
     * @return the updated provider, or {@code null} if no provider has that ID
     */
    @Transactional
    @CompileDynamic
    @Requires({ args.id })
    TAuthenticationProvider update(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TAuthenticationProvider obj = get(args.id)
        if (!obj) {
            return null
        }

        Map updateArgs = args.findAll { String name, Object value ->
            obj.hasProperty(name) && name !in [
                'tenant', 'providerType', 'sequence', 'authenticationIdentities',
            ]
        }
        if (obj.providerType != AuthenticationProviderType.LOCAL) updateArgs.remove('canChangePassword')
        if (!args.managerPassword) updateArgs.remove('managerPassword')
        if (!args.clientSecret) updateArgs.remove('clientSecret')

        obj.properties = updateArgs

        if (obj.providerType == AuthenticationProviderType.LOCAL) obj.enabled = true
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Deletes a provider belonging to the request or current tenant if it exists.
     *
     * @param id provider identifier
     */
    @Transactional
    void delete(Serializable id) {
        TAuthenticationProvider obj = getForCurrentTenant(id)
        if (obj) {
            obj.delete(flush: true)
        }
    }

    /**
     * Resolves the tenant from the request host, then from the current or default tenant context.
     *
     * @return resolved tenant, or {@code null} if none can be found
     */
    @CurrentTenant
    private TTenant getRequestOrCurrentTenant() {
        if (hasRequest()) {
            String host = request.getHeader('host')
            TTenant tenant = tenantService.getByHost(host)
            if (tenant) return tenant
        }
        String tenantId = tenantService.currentTenantId ?: tenantService.defaultTenantId
        return tenantService.getByTenantId(tenantId)
    }

}
