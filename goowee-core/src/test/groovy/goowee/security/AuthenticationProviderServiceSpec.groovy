/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.security

import goowee.application.TConnectionSource
import goowee.tenant.TTenant
import goowee.tenant.TenantService
import grails.testing.gorm.DataTest
import grails.testing.services.ServiceUnitTest
import spock.lang.Specification

class AuthenticationProviderServiceSpec extends Specification implements ServiceUnitTest<AuthenticationProviderService>, DataTest {

    Class<?>[] getDomainClassesToMock() {
        [TAuthenticationProvider, TTenant, TConnectionSource] as Class<?>[]
    }

    void 'installs OIDC providers with default redirect URIs'() {
        given:
        TTenant tenant = createTenant()
        service.tenantService = Stub(TenantService) {
            getByTenantId('test-tenant') >> tenant
        }

        when:
        service.tenantInstall('test-tenant')

        then:
        TAuthenticationProvider.findByTenantAndProviderType(tenant, AuthenticationProviderType.OIDC_GOOGLE).redirectUri ==
            'https://app.example.com/authentication/oidc/OIDC_GOOGLE'
        TAuthenticationProvider.findByTenantAndProviderType(tenant, AuthenticationProviderType.OIDC_MS_ENTRA).redirectUri ==
            'https://app.example.com/authentication/oidc/OIDC_MS_ENTRA'
        TAuthenticationProvider.findByTenantAndProviderType(tenant, AuthenticationProviderType.OIDC_SAP_IAS).redirectUri ==
            'https://app.example.com/authentication/oidc/OIDC_SAP_IAS'
        TAuthenticationProvider.findByTenantAndProviderType(tenant, AuthenticationProviderType.OIDC_GENERIC).redirectUri ==
            'https://app.example.com/authentication/oidc/OIDC_GENERIC'
    }

    void 'fills a missing redirect URI without replacing a configured one'() {
        given:
        TTenant tenant = createTenant()
        new TAuthenticationProvider(
            tenant: tenant,
            providerType: AuthenticationProviderType.OIDC_GOOGLE,
            sequence: 5,
            enabled: false,
            discoveryUri: 'https://accounts.google.com/.well-known/openid-configuration',
        ).save(failOnError: true)
        new TAuthenticationProvider(
            tenant: tenant,
            providerType: AuthenticationProviderType.OIDC_MS_ENTRA,
            sequence: 6,
            enabled: false,
            redirectUri: 'https://login.example.org/auth/callback',
        ).save(failOnError: true)
        service.tenantService = Stub(TenantService) {
            getByTenantId('test-tenant') >> tenant
        }

        when:
        service.tenantInstall('test-tenant')

        then:
        TAuthenticationProvider.findByTenantAndProviderType(tenant, AuthenticationProviderType.OIDC_GOOGLE).redirectUri ==
            'https://app.example.com/authentication/oidc/OIDC_GOOGLE'
        TAuthenticationProvider.findByTenantAndProviderType(tenant, AuthenticationProviderType.OIDC_MS_ENTRA).redirectUri ==
            'https://login.example.org/auth/callback'
    }

    private static TTenant createTenant() {
        TConnectionSource connectionSource = new TConnectionSource(
            name: 'test-tenant',
            driverClassName: 'org.h2.Driver',
            dbCreate: 'create-drop',
            username: 'sa',
        ).save(failOnError: true)
        return new TTenant(
            tenantId: 'test-tenant',
            description: 'Test tenant',
            deletable: false,
            connectionSource: connectionSource,
        ).save(failOnError: true)
    }
}
