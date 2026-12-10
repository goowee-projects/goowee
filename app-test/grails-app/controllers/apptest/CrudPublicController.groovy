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
package apptest

import goowee.application.GooweeApplication
import goowee.elements.ElementsController
import goowee.elements.components.Button
import goowee.elements.components.Label
import goowee.elements.contents.ContentBlank
import goowee.elements.contents.ContentCreate
import goowee.elements.contents.ContentEdit
import goowee.elements.contents.ContentTable
import goowee.elements.controls.TextField
import goowee.utils.LocaleUtils
import grails.plugin.springsecurity.annotation.Secured
import groovy.util.logging.Slf4j

@Slf4j
@Secured(['permitAll'])
class CrudPublicController implements ElementsController {

    CompanyService companyService
    GooweeApplication gooweeApplication

    def index() {
        def c = createContent(ContentTable)
        c.header.addBackButton(
            action: 'languages',
            text: message('default.language.' + applicationLanguage(currentLanguage)),
            image: languageFlag(currentLanguage),
            modal: true,
        )

        c.addComponentBefore(
            'table',
            Label,
            'publicInfo',
            [text: 'This page can be viewed without accessing the shell and contains only what is defined in the Content.'],
        )

        c.table.with {
            filters.with {
                addField(
                    class: TextField,
                    id: 'find',
                    label: 'Name',
                    cols: 12,
                )
            }

            sortable = [
                name: 'asc',
            ]
            columns = [
                'dateCreated',
                'name',
            ]
        }

        def filters = c.table.filterParams
        c.table.body = companyService.list(filters, c.table.fetchParams)
        c.table.paginate = companyService.count(filters)

        display content: c
    }

    def languages() {
        def c = createContent(ContentBlank)

        gooweeApplication.languages.eachWithIndex { String language, int index ->
            c.addComponent(Button, "language${index}", [
                text: message('default.language.' + language),
                image: languageFlag(language),
                action: 'setLanguage',
                params: [language: language],
            ])
        }

        display content: c, modal: true
    }

    def setLanguage() {
        String language = params.language?.toString()
        if (!(language in gooweeApplication.languages)) {
            language = currentLanguage
        }

        currentLanguage = language
        display controller: 'crudPublic', action: 'index', direct: true
    }

    private String languageFlag(String language) {
        return 'libs/flags/' + LocaleUtils.getFlagCode(language) + '.svg'
    }

    private String applicationLanguage(String language) {
        return gooweeApplication.languages.find { String availableLanguage ->
            availableLanguage.equalsIgnoreCase(language)
        } ?: language
    }

    private buildForm(TCompany obj = null) {
        def c = obj
            ? createContent(ContentEdit)
            : createContent(ContentCreate)

        c.form.with {
            validate = TCompany
            addField(
                class: TextField,
                id: 'name',
                cols: 12,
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
        def obj = companyService.create(params)
        if (obj.hasErrors()) {
            display errors: obj
            return
        }

        display action: 'index'
    }

    def edit() {
        def obj = companyService.get(params.id)
        def c = buildForm(obj)
        display content: c, modal: true
    }

    def onEdit() {
        def obj = companyService.update(params)
        if (obj.hasErrors()) {
            display errors: obj
            return
        }

        display action: 'index'
    }

    def onDelete() {
        try {
            companyService.delete(params.id)
            display action: 'index'

        } catch (e) {
            display exception: e
        }
    }
}
