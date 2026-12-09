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

import goowee.elements.ElementsController
import goowee.elements.components.Header
import goowee.elements.contents.ContentForm

class ComponentsInFormController implements ElementsController {

    def index() {
        def c = createContent(ContentForm)
        c.header.addNextButton(
            action: 'index',
            modal: true,
            text: 'Open in modal',
            icon: 'fa-window-maximize',
        )

        Header nextHeader = c.form.addField(
            class: Header,
            id: 'headerWithNextButton',
            text: 'Header with nextButton',
            icon: 'fa-circle-info',
        ).component as Header
        nextHeader.addNextButton(action: 'index')

        Header backHeader = c.form.addField(
            class: Header,
            id: 'headerWithBackButton',
            text: 'Header with backButton',
            icon: 'fa-circle-info',
        ).component as Header
        backHeader.addBackButton()

        Header bothHeader = c.form.addField(
            class: Header,
            id: 'headerWithBothButtons',
            text: 'Header with both buttons',
            icon: 'fa-circle-info',
        ).component as Header
        bothHeader.addBackButton()
        bothHeader.addNextButton(action: 'index')

        ComponentsShowcase.addToForm(c.form, linkPublicResource('images/apple_small.png'))
        ComponentsShowcase.addTableToContent(c)

        display content: c
    }
}
