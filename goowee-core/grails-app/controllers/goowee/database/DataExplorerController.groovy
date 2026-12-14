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
package goowee.database

import goowee.elements.ElementsController
import goowee.elements.components.Button
import goowee.elements.components.Form
import goowee.elements.components.Table
import goowee.elements.components.TableRow
import goowee.elements.contents.ContentCreate
import goowee.elements.contents.ContentEdit
import goowee.elements.contents.ContentForm
import goowee.elements.controls.*
import goowee.elements.core.Elements
import goowee.elements.core.Hotkey
import goowee.elements.style.TextDefault
import goowee.security.SecurityService
import goowee.tenant.TenantService
import goowee.types.Types
import grails.plugin.springsecurity.annotation.Secured

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Secured(['ROLE_DEVELOPER'])
class DataExplorerController implements ElementsController {

    SecurityService securityService
    TenantService tenantService
    ConnectionSourceService connectionSourceService
    DataExplorerService dataExplorerService

    def index() {
        def c = createContent()

        c.header.nextButton.text = 'dataExplorer.sqlConsole'
        c.header.nextButton.icon = 'fa-pen-to-square'
        c.header.nextButton.action = 'sqlConsole'
        c.header.nextButton.primary = false
        c.header.nextButton.hotkey = Hotkey.F12

        def resetPagination = false
        String tenantId = params.tenantId ?: controllerSession['tenantId'] ?: securityService.currentUser.tenant.tenantId
        def tenantChanged = params.tenantId && params.tenantId != controllerSession['tenantId']
        if (tenantChanged) {
            resetPagination = true
            controllerSession.remove('domainClass')
            controllerSession.remove('domainClassName')
        }
        controllerSession['tenantId'] = tenantId

        List<String> availableDomainClassNames = dataExplorerService.getAvailableDomainClassNames(tenantId)
        String domainClassName = tenantChanged ? null : params.domainClassName ?: controllerSession['domainClassName']
        if (domainClassName && domainClassName !in availableDomainClassNames) {
            domainClassName = null
            controllerSession.remove('domainClass')
        }
        if (params.domainClassName && params.domainClassName != controllerSession['domainClassName']) resetPagination = true
        controllerSession['domainClassName'] = domainClassName
        Class domainClass
        if (domainClassName) {
            domainClass = grailsApplication.getDomainClass(domainClassName).clazz
            controllerSession['domainClass'] = domainClass
        }

        def form = c.addComponent(Form)
        form.with {
            sticky = true
            if (securityService.isSuperAdmin()) {
                addField(
                    class: Select,
                    id: 'tenantId',
                    optionsFromRecordset: tenantService.list(),
                    keys: ['tenantId'],
                    allowClear: false,
                    defaultValue: tenantId,
                    onChange: 'onChangeTenant',
                    submit: 'form',
                    cols: 3,
                )
            } else {
                addField(
                    class: TextField,
                    id: 'tenantId',
                    defaultValue: tenantId,
                    readonly: true,
                    cols: 3,
                )
            }

            addField(
                class: Select,
                id: 'domainClassName',
                optionsFromList: availableDomainClassNames,
                defaultValue: domainClassName,
                renderTextPrefix: false,
                allowClear: true,
                search: true,
                onChange: 'index',
                submit: 'form',
                cols: 7,
            )
            addField(
                class: Button,
                id: 'btnCreate',
                action: 'create',
                text: TextDefault.CREATE,
                icon: 'fa-plus',
                primary: true,
                hotkey: Hotkey.ENTER,
                readonly: !domainClassName,
                cols: 2,
            )
        }

        def table = c.addComponent(Table)
        if (resetPagination) table.pagination.reset()
        if (domainClassName) {
            table.with {
                filters.with {
                    fold = true
                    addField(
                        class: NumberField,
                        id: 'id',
                        label: 'Id',
                        cols: 2,
                    )
                    addField(
                        class: TextField,
                        id: 'find',
                        label: TextDefault.FIND,
                        cols: 10,
                    )
                }

                columns = dataExplorerService.getDomainColumns(domainClass)
                labels = dataExplorerService.getDomainFieldNames(domainClass)
                sortable = [id: 'desc']

                body.eachRow { TableRow row, Map values ->
                }
            }

            Map records = dataExplorerService.listRecords(tenantId, domainClass, table.filterParams, table.fetchParams)
            table.body = records.records
            table.paginate = records.count
        }

        display content: c
    }

    def onChangeTenant() {
        String tenantId = params.tenantId
        List options = Select.optionsFromList(
            list: dataExplorerService.getAvailableDomainClassNames(tenantId),
            renderTextPrefix: false,
        )

        def t = createTransition()
        t.set('domainClassName', 'options', options)
        t.setValue('domainClassName', null)
        display transition: t
    }

    private buildForm(String tenantId, Class domainClass, Object obj = null) {
        def c = obj
            ? createContent(ContentEdit)
            : createContent(ContentCreate)

        c.header.text = domainClass.simpleName

        c.form.with {
            validate = domainClass

            addField(
                class: NumberField,
                id: 'id',
                label: 'id',
                readonly: true,
            )

            for (property in dataExplorerService.getDomainProperties(domainClass)) {
                Class propertyClass = property.value.property.propertyType
                String propertyName = property.key

                if (Types.isRegistered(propertyClass)) {
                    addField(
                        class: Types.getTypeField(propertyClass),
                        id: propertyName,
                        label: propertyName,
                    )
                    continue
                }

                if (Elements.isDomainClass(propertyClass)) {
                    addField(
                        class: Select,
                        id: propertyName,
                        label: propertyName,
                        optionsFromRecordset: propertyClass.list(),
                    )
                    continue
                }

                Class fieldClass
                switch (propertyClass) {
                    case String:
                        fieldClass = TextField
                        break

                    case Number:
                        fieldClass = NumberField
                        break

                    case Boolean:
                        fieldClass = Checkbox
                        break

                    case LocalDateTime:
                        fieldClass = DateTimeField
                        break

                    case LocalDate:
                        fieldClass = DateField
                        break

                    case LocalTime:
                        fieldClass = TimeField
                        break

                    default:
                        fieldClass = TextField
                }

                addField(
                    class: fieldClass,
                    id: propertyName,
                    label: propertyName,
                    text: propertyName,
                )

            }
        }

        if (obj) {
            c.form.values = obj
        }

        return c
    }

    def create() {
        String tenantId = controllerSession['tenantId']
        Class domainClass = controllerSession['domainClass']

        if (!domainClass) {
            display message: 'dataExplorer.select.table.first'
            return
        }

        def c = buildForm(tenantId, domainClass)
        display content: c, modal: true
    }

    def onCreate() {
        String tenantId = controllerSession['tenantId']
        Class domainClass = controllerSession['domainClass']

        def obj = dataExplorerService.createRecord(tenantId, domainClass, params)
        if (obj.hasErrors()) {
            display errors: obj
            return
        }

        display action: 'index'
    }

    def edit() {
        String tenantId = controllerSession['tenantId']
        Class domainClass = controllerSession['domainClass']

        def obj = dataExplorerService.getRecord(tenantId, domainClass, params.id as Serializable)
        def c = buildForm(tenantId, domainClass, obj)
        display content: c, modal: true
    }

    def onEdit() {
        String tenantId = controllerSession['tenantId']
        Class domainClass = controllerSession['domainClass']

        def obj = dataExplorerService.updateRecord(tenantId, domainClass, params.id as Serializable, params)
        if (obj.hasErrors()) {
            display errors: obj
            return
        }

        display action: 'index'
    }

    def onDelete() {
        String tenantId = controllerSession['tenantId']
        Class domainClass = controllerSession['domainClass']

        try {
            dataExplorerService.deleteRecord(tenantId, domainClass, params.id as Serializable)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }

    def sqlConsole() {
        def c = createContent(ContentForm)

        c.header.nextButton.action = 'onExecuteSql'
        c.header.nextButton.text = TextDefault.EXECUTE
        c.header.nextButton.icon = 'fa-play'

        c.form.with {
            addField(
                class: Select,
                id: 'connectionSource',
                optionsFromRecordset: connectionSourceService.list(),
                keys: ['name'],
                allowClear: false,
                defaultValue: tenantService.defaultTenantId,
            )
            addField(
                class: Textarea,
                id: 'sql',
                rows: 4,
            )
        }

        display content: c, modal: true, large: true
    }

    def onExecuteSql() {
        try {
            dataExplorerService.executeSql(params.connectionSource, params.sql)
            display message: 'dataExplorer.sql.console.execution.success'

        } catch (Exception e) {
            display exception: e
        }
    }

}
