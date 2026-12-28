/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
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
import grails.gorm.transactions.Transactional
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException

import java.time.LocalDateTime

/**
 * Loads or creates the local user associated with an authenticated identity.
 */
@CompileStatic
class AuthenticationUserProvisioningService implements WebRequestAware {

    TenantService tenantService
    SecurityService securityService
    UserDetailsService userDetailsService

    /**
     * Finds or creates the local user associated with an LDAP identity and updates its LDAP metadata.
     * The username is the normalized email when available, or the LDAP UID otherwise.
     *
     * @param ldapUid authenticated LDAP user identifier
     * @param profile optional user profile fields such as email, name, telephone, and note
     * @return Spring Security details for the provisioned user
     * @throws UsernameNotFoundException if the LDAP identifier or tenant cannot be resolved
     */
    @Transactional
    @CompileDynamic
    UserDetails ensureLdapUser(String ldapUid, Map profile = [:]) {
        if (!ldapUid) {
            throw new UsernameNotFoundException('Authenticated identity has no username')
        }

        String email = profile.email as String
        String username = email?.trim()?.toLowerCase(Locale.ROOT) ?: ldapUid
        String firstname = (profile.firstname as String)?.trim()
        String lastname = (profile.lastname as String)?.trim()
        if (!firstname) firstname = null
        if (!lastname) lastname = null

        String tenantId = tenantService.getTenantIdByRequest(request) ?: tenantService.defaultTenantId
        if (!tenantId) {
            throw new UsernameNotFoundException('Unable to resolve tenant for authenticated user')
        }
        TUser user = securityService.getUserByTenantIdAndUsername(tenantId, username)
        LocalDateTime lastAccess = LocalDateTime.now()
        if (!user) {
            tenantService.withTenant(tenantId) {
                user = securityService.createUser(
                    tenantId: tenantId,
                    username: username,
                    password: securityService.generatePassword(),
                    firstname: firstname,
                    lastname: lastname,
                    email: email,
                    telephone: profile.telephone,
                    note: profile.note,
                    failOnError: true,
                )
            }
        }

        user.username = username
        user.email = email
        user.ldapUid = ldapUid
        user.ldapLastAccess = lastAccess
        user.save(flush: true, failOnError: true)
        return userDetailsService.loadUserByUsername(username)
    }

    /**
     * Finds or creates the local user associated with an IBM identity and updates its IBM metadata.
     * The IBM UID is trimmed and uppercased; the normalized email is used as the username when present.
     *
     * @param ibmUid authenticated IBM user identifier
     * @param profile optional user profile fields such as email
     * @return Spring Security details for the provisioned user
     * @throws UsernameNotFoundException if the IBM identifier or tenant cannot be resolved
     */
    @Transactional
    @CompileDynamic
    UserDetails ensureIbmUser(String ibmUid, Map profile = [:]) {
        if (!ibmUid?.trim()) throw new UsernameNotFoundException('Authenticated identity has no username')
        String normalizedUid = ibmUid.trim().toUpperCase(Locale.ROOT)
        String email = profile.email as String
        String username = email?.trim()?.toLowerCase(Locale.ROOT) ?: normalizedUid
        String tenantId = tenantService.getTenantIdByRequest(request) ?: tenantService.defaultTenantId
        if (!tenantId) throw new UsernameNotFoundException('Unable to resolve tenant for authenticated user')

        TUser user = securityService.getUserByTenantIdAndUsername(tenantId, username)
        if (!user) {
            tenantService.withTenant(tenantId) {
                user = securityService.createUser(
                    tenantId: tenantId,
                    username: username,
                    password: securityService.generatePassword(),
                    email: email,
                    failOnError: true,
                )
            }
        }
        user.username = username
        user.email = email
        user.ibmUid = normalizedUid
        user.ibmLastAccess = LocalDateTime.now()
        user.save(flush: true, failOnError: true)
        return userDetailsService.loadUserByUsername(user.username)
    }

    /**
     * Finds or creates a local user for an OpenID Connect identity and records the identity link.
     * Existing identity links have their last access time refreshed.
     *
     * @param provider OpenID Connect provider that authenticated the user
     * @param issuer identity issuer
     * @param subject identity subject
     * @param profile OpenID Connect claims, including the required email claim
     * @return Spring Security details for the linked or provisioned user
     * @throws UsernameNotFoundException if provider, identity claims, email, or tenant are missing
     */
    @Transactional
    @CompileDynamic
    UserDetails ensureOidcUser(TAuthenticationProvider provider, String issuer, String subject, Map profile) {
        if (!provider?.providerType?.isOidcProvider() || !issuer || !subject) {
            throw new UsernameNotFoundException('OIDC identity has no provider, issuer or subject')
        }

        String email = profile.email as String
        String username = email?.trim()?.toLowerCase(Locale.ROOT)
        if (!username) {
            throw new UsernameNotFoundException('Authenticated identity has no email')
        }

        TTenant tenant = provider.tenant
        if (!tenant) {
            throw new UsernameNotFoundException('OIDC provider has no tenant')
        }

        TUserAuthenticationIdentity identity = TUserAuthenticationIdentity.where {
            issuer == issuer && subject == subject &&
                provider.tenant.id == tenant.id && user.tenant.id == tenant.id
        }.get() as TUserAuthenticationIdentity
        if (identity) {
            identity.lastAccess = LocalDateTime.now()
            identity.save(flush: true, failOnError: true)
            return userDetailsService.loadUserByUsername(identity.user.username)
        }

        Map provisionedUser = loadOrCreateUser(
            username,
            tenant.tenantId,
            [
                firstname: profile.given_name,
                lastname : profile.family_name,
                email    : email,
            ],
        )
        UserDetails details = provisionedUser.details as UserDetails
        TUser user = provisionedUser.user as TUser

        new TUserAuthenticationIdentity(
            user: user,
            provider: provider,
            issuer: issuer,
            subject: subject,
            lastAccess: LocalDateTime.now(),
        ).save(flush: true, failOnError: true)
        return details
    }

    /**
     * Loads a local user by username, creating it from the supplied profile if it does not exist.
     *
     * @param username local username
     * @param tenantId tenant in which to create the user
     * @param profile user properties to apply if the user must be created
     * @return Spring Security details for the existing or newly created user
     * @throws UsernameNotFoundException if the username is missing
     */
    @CompileDynamic
    private Map loadOrCreateUser(String username, String tenantId, Map profile) {
        if (!username) {
            throw new UsernameNotFoundException('Authenticated identity has no username')
        }

        String firstname = (profile.firstname as String)?.trim()
        String lastname = (profile.lastname as String)?.trim()
        if (!firstname) {
            firstname = null
        }
        if (!lastname) {
            lastname = null
        }

        TUser user = securityService.getUserByTenantIdAndUsername(tenantId, username)
        if (!user) {
            tenantService.withTenant(tenantId) {
                user = securityService.createUser(
                    tenantId: tenantId,
                    username: username,
                    password: securityService.generatePassword(),
                    firstname: firstname,
                    lastname: lastname,
                    email: profile.email,
                    telephone: profile.telephone,
                    note: profile.note,
                    failOnError: true,
                )
            }
        }

        if (!user) {
            throw new UsernameNotFoundException('Unable to load the provisioned OIDC user')
        }

        UserDetails details = userDetailsService.loadUserByUsername(username)
        return [user: user, details: details]
    }
}
