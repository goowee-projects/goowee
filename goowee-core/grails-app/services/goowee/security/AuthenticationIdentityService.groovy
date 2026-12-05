/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.security

import goowee.tenant.TTenant
import grails.gorm.DetachedCriteria
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic

/**
 * Manages links between users and their external authentication identities.
 */
@Transactional
@CompileStatic
class AuthenticationIdentityService {

    AuthenticationProviderService authenticationProviderService
    SecurityService securityService

    /**
     * Checks whether a user has at least one linked authentication identity.
     *
     * @param user user to inspect
     * @return {@code true} if the user has a linked identity
     */
    @CompileDynamic
    Boolean hasIdentity(TUser user) {
        return user?.authenticationIdentities?.isEmpty() == false
    }

    /**
     * Finds an OpenID Connect provider by ID, applying current-tenant restrictions unless
     * the caller is a super administrator.
     *
     * @param providerId provider identifier
     * @param superAdmin whether to allow looking up a provider across tenants
     * @return the matching OpenID Connect provider, or {@code null} if it is unavailable
     */
    @CompileDynamic
    TAuthenticationProvider getProvider(Serializable providerId, Boolean superAdmin) {
        TAuthenticationProvider provider
        if (superAdmin) {
            provider = authenticationProviderService.get(providerId)

        } else {
            provider = authenticationProviderService.getForCurrentTenant(providerId)
        }

        if (!provider) { return null }
        if (!provider.providerType.isOidcProvider()) { return null }

        return provider
    }

    /**
     * Builds an identity query filtered by the supplied identity, user, provider type,
     * issuer, subject, and provider values.
     *
     * @param filters identity filter values
     * @return matching authentication identity criteria
     */
    @CompileDynamic
    private DetachedCriteria<TUserAuthenticationIdentity> buildQuery(Map filters = [:]) {
        DetachedCriteria<TUserAuthenticationIdentity> query = TUserAuthenticationIdentity.where {}

        if (filters.containsKey('id')) { query = query.where { id == filters.id } }
        if (filters.containsKey('user')) { query = query.where { user.id == filters.user } }
        if (filters.containsKey('providerType')) { query = query.where { provider.providerType == filters.providerType } }
        if (filters.issuer) { query = query.where { issuer =~ "%${filters.issuer}%" } }
        if (filters.subject) { query = query.where { subject =~ "%${filters.subject}%" } }
        if (filters.provider) {
            query = query.where {
                provider == filters.provider && user.tenant.id == filters.provider.tenant.id
            }
        }

        return query
    }

    /**
     * Returns fetch options that eagerly load an identity's user and provider.
     *
     * @return user and provider fetch options
     */
    private Map getFetch() {
        return [user: 'join', provider: 'join']
    }

    /**
     * Returns complete fetch options for an identity.
     *
     * @return fetch options for the identity's user and provider
     */
    private Map getFetchAll() {
        return fetch + [:]
    }

    /**
     * Lists identities linked to an OpenID Connect provider, optionally applying further filters.
     * Results are ordered by issuer and subject by default.
     *
     * @param providerId provider identifier
     * @param filterParams additional identity filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching identities, or an empty list if the provider is missing or not OpenID Connect
     */
    @CompileDynamic
    List<TUserAuthenticationIdentity> listByProvider(Serializable providerId, Map filterParams = [:], Map fetchParams = [:]) {
        TAuthenticationProvider provider = authenticationProviderService.get(providerId)
        if (!provider || !provider.providerType.isOidcProvider()) {
            return []
        }

        if (!fetchParams.sort) {
            fetchParams.sort = [issuer: 'asc', subject: 'asc']
        }

        fetchParams.fetch = fetch
        DetachedCriteria<TUserAuthenticationIdentity> query = buildQuery(filterParams + [provider: provider])
        return query.list(fetchParams)
    }

    /**
     * Counts identities linked to an OpenID Connect provider that match the supplied filters.
     *
     * @param providerId provider identifier
     * @param filterParams additional identity filters
     * @return number of matching identities, or zero if the provider is missing or not OpenID Connect
     */
    @CompileDynamic
    Number countByProvider(Serializable providerId, Map filterParams = [:]) {
        TAuthenticationProvider provider = authenticationProviderService.get(providerId)
        if (!provider || !provider.providerType.isOidcProvider()) {
            return 0
        }

        DetachedCriteria<TUserAuthenticationIdentity> query = buildQuery(filterParams + [provider: provider])
        return query.count()
    }

    /**
     * Lists identities linked to a user, ordered by issuer and subject by default.
     *
     * @param userId user identifier
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return identities linked to the user
     */
    @CompileDynamic
    List<TUserAuthenticationIdentity> listByUser(Serializable userId, Map fetchParams = [:]) {
        if (!fetchParams.sort) {
            fetchParams.sort = [issuer: 'asc', subject: 'asc']
        }

        fetchParams.fetch = fetch
        DetachedCriteria<TUserAuthenticationIdentity> query = buildQuery(user: userId)
        return query.list(fetchParams)
    }

    /**
     * Finds an identity by its identifier, loading its user and provider.
     *
     * @param id identity identifier
     * @return the matching identity, or {@code null} if none exists
     */
    @CompileDynamic
    TUserAuthenticationIdentity get(Serializable id) {
        return buildQuery(id: id).get(fetch: fetchAll) as TUserAuthenticationIdentity
    }

    /**
     * Lists the users belonging to an OpenID Connect provider's tenant.
     *
     * @param providerId provider identifier
     * @param superAdmin whether the provider may be resolved across tenants
     * @return tenant users ordered by username, or an empty list if the provider is unavailable
     */
    @CompileDynamic
    List<TUser> listUsers(Serializable providerId, Boolean superAdmin) {
        TAuthenticationProvider provider = getProvider(providerId, superAdmin)
        if (!provider) {
            return []
        }

        DetachedCriteria<TUser> query = TUser.where { tenant == provider.tenant }
        return query.list(sort: 'username', order: 'asc', fetch: [tenant: 'join'])
    }

    /**
     * Creates an identity linking a tenant user to an OpenID Connect provider.
     *
     * @param args provider ID, user ID, issuer, and subject
     * @return the created identity, or {@code null} if the provider is unavailable
     */
    @CompileDynamic
    TUserAuthenticationIdentity create(Map args = [:]) {
        TAuthenticationProvider provider = getProvider(args.providerId as Serializable, securityService.isSuperAdmin())
        if (!provider) {
            return null
        }

        TUser user = getProviderUser(args.user as Serializable, provider.tenant)
        TUserAuthenticationIdentity identity = new TUserAuthenticationIdentity(
            user: user,
            provider: provider,
            issuer: args.issuer,
            subject: args.subject,
        )

        identity.save(flush: true)
        return identity
    }

    /**
     * Updates the user, issuer, and subject associated with an identity.
     *
     * @param args identity ID and updated user ID, issuer, and subject
     * @return the updated identity, or {@code null} if no identity has that ID
     */
    @CompileDynamic
    @Requires({ args.id })
    TUserAuthenticationIdentity update(Map args = [:]) {
        TUserAuthenticationIdentity identity = get(args.id)
        if (!identity) {
            return null
        }

        identity.user = getProviderUser(args.user as Serializable, identity.user.tenant)
        identity.issuer = args.issuer
        identity.subject = args.subject
        identity.save(flush: true)

        return identity
    }

    /**
     * Deletes an identity if it exists.
     *
     * @param id identity identifier
     */
    @CompileDynamic
    void delete(Serializable id) {
        TUserAuthenticationIdentity identity = get(id)
        if (identity) {
            identity.delete(flush: true)
        }
    }

    /**
     * Finds a user by ID within the given tenant.
     *
     * @param userId user identifier
     * @param tenant tenant that must own the user
     * @return the matching user, or {@code null} if the ID is empty or no tenant user matches
     */
    @CompileDynamic
    private TUser getProviderUser(Serializable userId, TTenant tenant) {
        if (!userId) {
            return null
        }

        return TUser.findByIdAndTenant(userId, tenant)
    }

}
