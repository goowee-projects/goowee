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
import goowee.elements.components.Header
import goowee.elements.components.Table
import goowee.elements.components.TableRow
import goowee.elements.contents.ContentCreate
import goowee.elements.contents.ContentEdit
import goowee.elements.contents.ContentTable
import goowee.elements.controls.Checkbox
import goowee.elements.controls.NumberField
import goowee.elements.controls.Select
import goowee.elements.controls.TextField
import goowee.elements.style.TextDefault
import goowee.security.SecurityService
import goowee.tenant.TenantService
import grails.plugin.springsecurity.annotation.Secured

@Secured(['ROLE_PRINTING'])
class PrintingPrinterController implements ElementsController {

    SecurityService securityService
    TenantService tenantService
    PrintingAgentService printingAgentService
    PrintingPrinterService printingPrinterService
    PrintingPrintService printingPrintService

    def index() {
        def c = createContent(ContentTable)
        c.table.with {
            filters.with {
                addField(
                        class: Select,
                        id: 'printingAgent',
                        optionsFromRecordset: printingAgentService.list(),
                        cols: 3,
                )
                addField(
                        class: TextField,
                        id: 'find',
                        label: TextDefault.FIND,
                        cols: 9,
                )
            }

            actionbar.addAction(
                    controller: 'printingAgent',
                    icon: 'fa-print',
            )

            actions.with {
                removeDefaultAction()
                removeTailAction()
                addDefaultAction(
                        action: 'edit',
                        text: '',
                        tooltip: TextDefault.EDIT,
                        icon: 'fa-pencil-alt',
                )
                addTailAction(
                        controller: 'printingQueue',
                        text: '',
                        tooltip: 'printingPrinter.printingQueueIndex',
                        icon: 'fa-layer-group',
                )
            }

            groupActions.with {
                addAction(
                        action: 'onGroupEmptyQueue',
                        icon: 'fa-file-half-dashed',
                        text: 'printingPrinter.onEmptyQueue',
                        submit: ['table'],
                        confirmMessage: TextDefault.MESSAGE_CONFIRM_UNRECOVERABLE_OPERATION,
                )
                addAction(
                        action: 'onGroupEnable',
                        icon: 'fa-play',
                        text: 'printingPrinter.onEnable',
                        submit: ['table'],
                )
                addAction(
                        action: 'onGroupDisable',
                        icon: 'fa-pause',
                        text: 'printingPrinter.onDisable',
                        submit: ['table'],
                )
                addSeparator()
                addAction(
                        action: 'onGroupDelete',
                        icon: 'fa-trash-alt',
                        text: TextDefault.DELETE,
                        submit: ['table'],
                        confirmMessage: TextDefault.MESSAGE_CONFIRM_UNRECOVERABLE_OPERATION,
                )
            }

            keys = [
                    'printerId',
            ]
            sortable = [
                    name: 'asc',
                    printingAgent: 'asc',
            ]
            columns = [
                    'statusIcon',
                    'connectionIcon',
                    'queue',
                    'name',
                    'description',
                    'roleGroup',
                    'printingAgent',
            ]
            labels = [
                    statusIcon: '',
                    connectionIcon: '',
                    connected: '',
            ]

            body.eachRow { TableRow row, Map values ->
                def queueCount = printingPrintService.count(printer: values.id, printed: false)
                if (queueCount) {
                    values.queue = queueCount
                    row.cells.queue.icon = 'fa-file'
                    row.cells.queue.tag = true
                }

                row.cells.name.icon = 'fa-print'

                if (!values.dateConnected) {
                    row.cells.connectionIcon.with {
                        icon = 'fa-circle-exclamation'
                        tooltip = 'printingPrinter.undetected'
                    }
                }

                if (values.enabled) {
                    row.actions.addAction(
                            action: 'onDisable',
                            icon: 'fa-pause',
                    )
                } else {
                    row.cells.statusIcon.with {
                        icon = 'fa-circle-pause'
                        tooltip = TextDefault.DISABLED
                    }
                    row.actions.addAction(
                            action: 'onEnable',
                            icon: 'fa-play',
                    )
                }
                row.actions.with {
                    addSeparator()
                    addAction(
                            action: 'onPrintTest',
                            icon: 'fa-regular fa-file-alt',
                            confirmMessage: 'printingQueue.test.print.confirm',
                    )
                    addAction(
                            action: 'onEmptyQueue',
                            icon: 'fa-file-half-dashed',
                            confirmMessage: TextDefault.MESSAGE_CONFIRM_UNRECOVERABLE_OPERATION,
                    )
                    addSeparator()
                    addAction(
                            action: 'onDelete',
                            icon: 'fa-trash-alt',
                            text: TextDefault.DELETE,
                            confirmMessage: TextDefault.MESSAGE_CONFIRM_UNRECOVERABLE_OPERATION,
                    )
                }
            }
        }

        def filters = c.table.filterParams
        c.table.body = printingPrinterService.list(filters, params)
        c.table.paginate = printingPrinterService.count(filters)

        display content: c
    }

    private buildForm(TPrintingPrinter obj = null) {
        def c = obj
                ? createContent(ContentEdit)
                : createContent(ContentCreate)

        c.form.with {
            validate = TPrintingPrinter
            addField(
                    class: Select,
                    id: 'printingAgent',
                    optionsFromRecordset: printingAgentService.list(),
            )
            addField(
                    class: TextField,
                    id: 'name',
                    cols: 7,
            )
            addField(
                    class: Select,
                    id: 'roleGroup',
                    optionsFromRecordset: securityService.listGroup(tenantId: tenantService.currentTenantId),
                    keys: ['name'],
                    search: false,
                    cols: 5,
            )
            addField(
                    class: TextField,
                    id: 'description',
                    cols: 9,
            )
            addField(
                    class: Checkbox,
                    id: 'enabled',
                    text: TextDefault.ENABLED,
                    label: '',
                    defaultValue: true,
                    cols: 3,
            )
            addField(
                    class: Header,
                    id: 'pageSetup',
                    icon: 'fa-expand',
            )
            addField(
                    class: NumberField,
                    id: 'width',
                    decimals: 2,
                    negative: false,
                    cols: 4,
            )
            addField(
                    class: NumberField,
                    id: 'height',
                    decimals: 2,
                    negative: false,
                    cols: 4,
            )
            addField(
                    class: Select,
                    id: 'rotation',
                    options: [0: 'ROTATION_0', 90: 'ROTATION_90', 180: 'ROTATION_180', 270: 'ROTATION_270'],
                    defaultValue: 0,
                    search: false,
                    cols: 4,
            )
            addField(
                    class: NumberField,
                    id: 'leftMargin',
                    decimals: 2,
                    negative: false,
                    cols: 4,
            )
            addField(
                    class: NumberField,
                    id: 'topMargin',
                    decimals: 2,
                    negative: false,
                    cols: 4,
            )
            addField(
                    class: Select,
                    id: 'orientation',
                    options: [0: 'LANDSCAPE', 1: 'REVERSE_LANDSCAPE', 2: 'PORTRAIT'],
                    defaultValue: 0,
                    search: false,
                    cols: 4,
            )
        }

        if (obj) {
            c.form.values = obj
        }

        return c
    }

    def create() {
        def c = buildForm()
        display content: c, modal: true
    }

    def onCreate() {
        printingPrinterService.resetRoleGroup(params.roleGroup)
        def obj = printingPrinterService.create(params)
        if (obj.hasErrors()) {
            display errors: obj

        } else {
            display action: 'index'
        }
    }

    def edit() {
        def obj = printingPrinterService.get(params.id)
        def c = buildForm(obj)
        display content: c, modal: true
    }

    def onEdit() {
        printingPrinterService.resetRoleGroup(params.roleGroup)
        def obj = printingPrinterService.update(params)
        if (obj.hasErrors()) {
            display errors: obj

        } else {
            display action: 'index'
        }
    }

    def onDelete() {
        try {
            printingPrinterService.delete(params.id)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onGroupDelete() {
        def ids = Table.getSelected(params)
        try {
            for (id in ids) {
                printingPrinterService.delete(id)
            }
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onEnable() {
        try {
            printingPrinterService.update(id: params.id, enabled: true)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onGroupEnable() {
        def ids = Table.getSelected(params)
        try {
            for (id in ids) {
                printingPrinterService.update(id: id, enabled: true)
            }
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onDisable() {
        try {
            printingPrinterService.update(id: params.id, enabled: false)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onGroupDisable() {
        def ids = Table.getSelected(params)
        try {
            for (id in ids) {
                printingPrinterService.update(id: id, enabled: false)
            }
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onPrintTest() {
        try {
            printingPrintService.printTestPage(params.id)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onEmptyQueue() {
        try {
            printingPrintService.emptyPrintQueue(params.id)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def onGroupEmptyQueue() {
        def ids = Table.getSelected(params)
        try {
            for (id in ids) {
                printingPrintService.emptyPrintQueue(id)
            }
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }
}
