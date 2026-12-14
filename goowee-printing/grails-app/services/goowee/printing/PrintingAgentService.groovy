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
package goowee.printing


import goowee.security.SecurityService
import goowee.security.TUser
import goowee.tenant.TenantService
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import org.springframework.transaction.annotation.Propagation

import java.time.LocalDateTime

@CurrentTenant
@CompileStatic
class PrintingAgentService {

    SecurityService securityService
    TenantService tenantService

    @CompileDynamic
    private DetachedCriteria<TPrintingAgent> buildQuery(Map filterParams) {
        def query = TPrintingAgent.where {}

        if (filterParams.id != null) query = query.where { id == filterParams.id }
        if (filterParams.name != null) query = query.where { name == filterParams.name }
        if (filterParams.username != null) query = query.where { username == filterParams.username }
        if (filterParams.find != null) {
            String search = filterParams.find.replaceAll('\\*', '%')
            query = query.where {
                true
                    || name =~ "%${search}%"
            }
        }

        return query
    }

    TPrintingAgent getByName(String name) {
        Map fetch = [:]
        return buildQuery(name: name).get(fetch: fetch)
    }

    TPrintingAgent getByUsername(String username) {
        Map fetch = [:]
        return buildQuery(username: username).get(fetch: fetch)
    }

    TPrintingAgent getByApiKey(String apiKey) {
        TUser user = securityService.getUserByApiKey(apiKey)
        if (!user) {
            return null
        }

        return getByUsername(user.username)
    }

    TPrintingAgent get(Serializable id) {
        Map fetch = [:]
        return buildQuery(id: id).get(fetch: fetch)
    }

    List<TPrintingAgent> list(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = 'name'

        fetchParams.fetch = [:]

        def query = buildQuery(filterParams)
        return query.list(fetchParams)
    }

    Number count(Map filterParams = [:]) {
        def query = buildQuery(filterParams)
        return query.count()
    }

    @Transactional
    TPrintingAgent create(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TPrintingAgent obj = new TPrintingAgent(args)
        obj.save(flush: true, failOnError: args.failOnError)

        if (!obj.hasErrors()) {
            String username = "printAgent${obj.id}"
            TUser printingAgentUser = securityService.createSystemUser(
                tenantId: tenantService.currentTenantId,
                username: username,
            )
            obj.username = printingAgentUser.username
            obj.save(flush: true, failOnError: args.failOnError)
        }

        return obj
    }

    @Transactional
    @CompileDynamic
    @Requires({ args.id })
    TPrintingAgent update(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TPrintingAgent obj = get(args.id)
        obj.properties = args

        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    void delete(Serializable id) {
        TPrintingAgent printingAgent = deleteAgent(id)
        if (!printingAgent) {
            return
        }

        TUser printingAgentUser = securityService.getUserByUsername(printingAgent.username)
        if (printingAgentUser) {
            securityService.deleteUser(printingAgentUser.id)
        }
    }

    @Transactional
    private TPrintingAgent deleteAgent(Serializable id) {
        TPrintingAgent agent = get(id)
        if (agent) {
            agent.delete(flush: true)
        }

        return agent
    }

    void synchronize(Serializable printingAgentId, Boolean reset = false) {
        update(
            id: printingAgentId,
            dateAcknowledged: reset ? null : LocalDateTime.now()
        )
    }
}
