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

import goowee.commons.http.server.HttpRequest
import goowee.elements.ElementsController
import goowee.elements.components.TableRow
import goowee.elements.contents.ContentTable
import goowee.elements.controls.Select
import goowee.elements.style.TextDefault
import goowee.security.SecurityService
import goowee.security.TUser
import goowee.tenant.TenantService
import grails.converters.JSON
import grails.plugin.springsecurity.annotation.Secured

@Secured(['ROLE_PRINT_MANAGER'])
class PrintingQueueController implements ElementsController {

    TenantService tenantService
    SecurityService securityService
    PrintingAgentService printingAgentService
    PrintingPrinterService printingPrinterService
    PrintingPrintService printingPrintService

    def index() {
        def printerId = requireParam('printerId')

        def c = createContent(ContentTable)
        c.header.removeNextButton()
        c.header.addCloseButton(controller: 'printingPrinter', action: 'index')
        c.header.icon = 'fa-print'
        c.header.text = printingPrinterService.get(printerId).name

        c.table.with {
            filters.with {
                addField(
                        class: Select,
                        id: 'printedList',
                        optionsFromList: ['printed.no', 'printed.yes'],
                        cols: 3,
                )
            }

            if (actionSession.printed == null) {
                filters['printedList'].value = 'printed.no'
            }

            actionbar.addAction(
                    controller: 'printingPrinter',
                    action: 'onEmptyQueue',
                    icon: 'fa-file-half-dashed',
                    text: 'printingPrinter.onEmptyQueue',
                    confirmMessage: TextDefault.MESSAGE_CONFIRM_UNRECOVERABLE_OPERATION,
                    params: [id: printerId],
            )

            actions.removeDefaultAction()

            sortable = [
                    dateCreated: 'desc',
            ]
            columns = [
                    'id',
                    'dateCreated',
                    'type',
                    'filename',
                    'template',
                    'quantity',
                    'printed',
            ]

            body.eachRow { TableRow row, Map values ->
                row.cells.type.tag = true
                row.cells.filename.icon = 'fa-file'

                if (values.type == PrintingPrintType.PDF) {
                    row.actions.addDefaultAction(
                            action: 'viewPrint',
                            icon: 'fa-eye',
                            params: [filename: values.filename],
                            targetNew: true,
                    )
                }
                row.actions.addAction(
                        action: 'onTogglePrinted',
                        icon: values.printed ? 'fa-circle-plus' : 'fa-circle-check',
                        text: values.printed ? 'printingQueue.markAsUnprinted' : 'printingQueue.markAsPrinted',
                        params: [printed: values.printed],
                )
            }
        }

        def filters = c.table.filterParams
        filters.printer = printerId
        if (filters.printedList != null) filters.printed = (filters.printedList == 'printed.yes')
        c.table.body = printingPrintService.list(filters, params)
        c.table.paginate = printingPrintService.count(filters)

        display content: c, modal: true, large: true, closeButton: false
    }

    def viewPrint() {
        download printingPrintService.tenantPrintQueueDirectory + params.filename, true
    }

    def onTogglePrinted() {
        try {
            printingPrintService.update(id: params.id, printed: !params.printed)
            display action: 'index', modal: true

        } catch (e) {
            display exception: e
        }
    }

    def onDelete() {
        try {
            printingPrintService.delete(params.id)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    @Secured(['IS_AUTHENTICATED_ANONYMOUSLY'])
    def get() {
        Map response = [:]
        def apiKey = request.getHeader('Auth-Token')
        if (!apiKey) {
            response.messageCode = 401
            response.message = "Unauthorized"
            render response as JSON
            return
        }

        TUser user = securityService.getUserByApiKey(apiKey)
        if (!user) {
            response.messageCode = 401
            response.message = "Unauthorized"
            render response as JSON
            return
        }

        tenantService.withTenant(user.tenant.tenantId) {
            TPrintingAgent printingAgent = printingAgentService.getByUsername(user.username)

            if (!printingAgent) {
                response.messageCode = -1
                response.message = "Print agent '${params.name}' is not configured for tenant '${user.tenant.tenantId}'"
                render response as JSON
                return
            }

            Map body = HttpRequest.bodyToMap(request)

            if (body) {
                Map printed = body.result as Map
                if (printed) {
                    try {
                        printingPrintService.update(id: printed.id, printed: true)
                        response.result = [id: printed.id, result: 'OK']

                    } catch (Exception ignore) {
                        response.results = [id: printed.id, result: 'ERR']
                    }

                    response.messageCode = 0
                    render response as JSON
                    return
                }

                Integer messageCode = body.messageCode as Integer ?: 0
                if (messageCode == 2) {
                    List<Map> syncPrinterList = body.printers as List<Map> ?: []
                    printingPrinterService.synchronizePrinters(printingAgent, syncPrinterList)

                    response.messageCode = 0
                    render response as JSON
                    return
                }
            }

            if (!printingAgent.dateAcknowledged) {
                response.messageCode = 1
                response.message = "Request for sync"
                render response as JSON
                return
            }

            response.printers = printingPrintService.getPrintQueue(printingAgent)
            response.messageCode = 0
            render response as JSON
        }
    }

    @Secured(['IS_AUTHENTICATED_ANONYMOUSLY'])
    def downloadResource() {
        def apiKey = request.getHeader('Auth-Token')
        if (!apiKey) {
            render status: 401
            return
        }

        TUser user = securityService.getUserByApiKey(apiKey)
        if (!user) {
            render status: 401
            return
        }

        String tenantId = user.tenant.tenantId
        String root = tenantService.getTenantPublicDir(tenantId)
        String pathname = params.pathname
        String resource =  root + pathname

        Boolean isValidPathname = !pathname.contains('..')
        if (!isValidPathname) {
            render status: 404
            return
        }

        download resource
    }
}
