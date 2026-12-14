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

import goowee.elements.ElementsController
import goowee.elements.components.TableRow
import goowee.elements.contents.ContentCreate
import goowee.elements.contents.ContentEdit
import goowee.elements.contents.ContentTable
import goowee.elements.controls.TextField
import goowee.elements.style.TextDefault
import goowee.security.SecurityService
import grails.plugin.springsecurity.annotation.Secured

@Secured(['ROLE_PRINT_MANAGER'])
class PrintingAgentController implements ElementsController {

    SecurityService securityService
    PrintingAgentService printingAgentService

    def index() {
        def c = createContent(ContentTable)

        c.header.addCloseButton(controller: 'printingPrinter', action: 'index')

        c.table.with {
            filters.with {
                addField(
                        class: TextField,
                        id: 'find',
                        label: TextDefault.FIND,
                        cols: 12,
                )
            }

            sortable = [
                    name: 'asc',
            ]
            columns = [
                    'name',
                    'apiKey',
                    'dateAcknowledged',
            ]
            body.eachRow { TableRow row, Map values ->
                values.apiKey = securityService.getUserByUsername(values.username)?.apiKey
                row.cells.apiKey.tag = true
                if (values.dateAcknowledged) {
                    row.actions.addAction(
                            action: 'onSynchronize',
                            icon: 'fa-cloud-arrow-down',
                            confirmMessage: 'printingAgent.onSynchronize.message',
                    )
                }
            }
        }

        def filters = c.table.filterParams
        c.table.body = printingAgentService.list(filters, params)
        c.table.paginate = printingAgentService.count(filters)

        display content: c, modal: true, large: true, closeButton: false
    }

    private buildForm(TPrintingAgent obj = null) {
        def c = obj
                ? createContent(ContentEdit)
                : createContent(ContentCreate)

        c.header.addBackButton(action: 'index')

        c.form.with {
            validate = TPrintingAgent
            addField(
                    class: TextField,
                    id: 'name',
            )
            addField(
                    class: TextField,
                    id: 'apiKey',
                    readonly: true,
            ).display = obj
        }

        if (obj) {
            c.form.values = obj
            c.form['apiKey'].value = securityService.getUserByUsername(obj.username)?.apiKey
        }

        return c
    }

    def create() {
        def c = buildForm()
        display content: c, modal: true, closeButton: false
    }

    def onCreate() {
        def obj = printingAgentService.create(params)
        if (obj.hasErrors()) {
            display errors: obj

        } else {
            display action: 'index', modal: true
        }
    }

    def edit() {
        def obj = printingAgentService.get(params.id)
        def c = buildForm(obj)
        display content: c, modal: true, closeButton: false
    }

    def onEdit() {
        def obj = printingAgentService.update(params)
        if (obj.hasErrors()) {
            display errors: obj

        } else {
            display action: 'index', modal: true
        }
    }

    def onDelete() {
        try {
            printingAgentService.delete(params.id)
            display action: 'index', modal: true

        } catch (e) {
            display exception: e
        }
    }

    def onSynchronize() {
        printingAgentService.synchronize(params.id, true)
        display controller: 'printingPrinter', action: 'index'
    }
}
