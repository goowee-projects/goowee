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


import goowee.elements.ElementsException
import goowee.security.SecurityService
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j

import java.time.LocalDateTime

@Slf4j
@CurrentTenant
@CompileStatic
class PrintingPrinterService {

    SecurityService securityService
    PrintingAgentService printingAgentService
    PrintingPrintService printingPrintService

    @CompileDynamic
    private DetachedCriteria<TPrintingPrinter> buildQuery(Map filterParams) {
        def query = TPrintingPrinter.where {}

        if (filterParams.containsKey('id')) query = query.where { id == filterParams.id }
        if (filterParams.containsKey('name')) query = query.where { name == filterParams.name }
        if (filterParams.containsKey('enabled')) query = query.where { enabled == filterParams.enabled }
        if (filterParams.containsKey('roleGroup')) query = query.where { roleGroup == filterParams.roleGroup }
        if (filterParams.containsKey('printingAgent')) query = query.where { printingAgent.id == filterParams.printingAgent }

        if (filterParams.find) {
            String search = filterParams.find.replaceAll('\\*', '%')
            query = query.where {
                true
                        || name =~ "%${search}%"
                        || description =~ "%${search}%"
            }
        }

        return query
    }

    TPrintingPrinter getByName(String name, Serializable printingAgentId) {
        Map fetch = [:]
        return buildQuery(name: name, printingAgent: printingAgentId).get(fetch: fetch)
    }

    TPrintingPrinter get(Serializable id) {
        Map fetch = [
                printingAgent : 'join',
        ]
        return buildQuery(id: id).get(fetch: fetch)
    }

    TPrintingPrinter getDefaultPrinter() {
        String roleGroup = securityService.currentUser.defaultGroup?.name ?: securityService.GROUP_USERS
        Map fetch = [
                printingAgent : 'join',
        ]
        TPrintingPrinter printer = buildQuery(roleGroup: roleGroup).get(fetch: fetch)
        if (!printer) {
            throw new ElementsException('No default printer found')
        }
        return printer
    }

    List<TPrintingPrinter> list(Map filters = [:], Map params = [:]) {
        if (!params.sort) params.sort = 'name'

        params.fetch = [
                printingAgent : 'join',
        ]

        def query = buildQuery(filters)
        return query.list(params)
    }

    Number count(Map filters = [:]) {
        def query = buildQuery(filters)
        return query.count()
    }

    @Transactional
    TPrintingPrinter create(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false
        if (args.enabled == null) args.enabled = true
        if (args.defaultPrinter == null) args.defaultPrinter = false
        if (args.online == null) args.online = false

        TPrintingPrinter obj = new TPrintingPrinter(args)
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    @Transactional
    @CompileDynamic
    @Requires({ args.id })
    TPrintingPrinter update(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TPrintingPrinter obj = get(args.id)
        obj.properties = args

        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    @Transactional
    void delete(Serializable id) {
        printingPrintService.emptyPrintQueue(id)
        TPrintingPrinter obj = get(id)
        obj.delete(flush: true)
    }

    void resetRoleGroup(String roleGroup) {
        if (!roleGroup)
            return

        for (TPrintingPrinter printer in list(roleGroup: roleGroup)) {
            update(id: printer.id, roleGroup: null)
        }
    }

    void synchronizePrinters(TPrintingAgent printingAgent, List<Map> syncPrinterList) {
        log.info "Synchronizing printers for agent ${printingAgent.name}"

        for (TPrintingPrinter printer in printingAgent.printers) {
            reset(printer.id)
        }

        log.info "Number of print services: " + syncPrinterList.size()

        def roleGroup = securityService.GROUP_USERS
        if (list(roleGroup: roleGroup)) {
            roleGroup = null
        } else {
            resetRoleGroup(roleGroup)
        }

        for (Map printer in syncPrinterList) {
            synchronize(printingAgent, printer.name.toString(), roleGroup, printer.defaultPrinter as Boolean)
            log.info "Printer: " + printer.name + (printer.defaultPrinter ? " (DEFAULT)" : "") + (printer.online ? " - ONLINE" : " - OFFLINE")
        }

        printingAgentService.synchronize(printingAgent.id)
    }

    private TPrintingPrinter reset(Serializable id) {
        return update(
                id: id,
                defaultPrinter: false,
                dateConnected: null,
        )
    }

    private TPrintingPrinter synchronize(TPrintingAgent printingAgent, String name, String roleGroup, Boolean defaultPrinter) {
        TPrintingPrinter obj = getByName(name, printingAgent.id)

        if (!obj) {
            obj = create(
                    name: name,
                    printingAgent: printingAgent.id,
            )
        }

        obj = update(
                id: obj.id,
                defaultPrinter: defaultPrinter,
                dateConnected: LocalDateTime.now(),
        )

        if (defaultPrinter && roleGroup && !obj.roleGroup) {
            obj = update(
                    id: obj.id,
                    roleGroup: roleGroup,
            )
        }

        return obj
    }

}
