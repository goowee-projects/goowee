/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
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
package goowee.tenant

import goowee.application.TConnectionSource
import grails.testing.gorm.DataTest
import grails.testing.services.ServiceUnitTest
import org.grails.datastore.mapping.multitenancy.resolvers.FixedTenantResolver
import spock.lang.Specification

class TenantServiceSpec extends Specification implements ServiceUnitTest<TenantService>, DataTest {

    Closure doWithConfig() {
        { config ->
            config.grails.gorm.multiTenancy.mode = 'DATABASE'
            config.grails.gorm.multiTenancy.tenantResolverClass = FixedTenantResolver
        }
    }

    Class<?>[] getDomainClassesToMock() {
        [TTenant, TConnectionSource] as Class<?>[]
    }

    void 'returns the existing tenant without applying creation side effects'() {
        given:
        TConnectionSource connectionSource = new TConnectionSource(
            name: 'test-tenant',
            driverClassName: 'org.h2.Driver',
            dbCreate: 'update',
            username: 'sa',
        ).save(failOnError: true)
        TTenant existingTenant = new TTenant(
            tenantId: 'test-tenant',
            description: 'Existing tenant',
            deletable: false,
            connectionSource: connectionSource,
        ).save(failOnError: true)
        TenantService tenantService = Spy(service) {
            getByTenantId('test-tenant') >> existingTenant
        }

        when:
        TTenant result = tenantService.create(
            tenantId: 'test-tenant',
            description: 'Replacement description',
            connectionSource: [:],
        )

        then:
        result.id == existingTenant.id
        result.description == 'Existing tenant'
        TTenant.count() == 1
    }
}
