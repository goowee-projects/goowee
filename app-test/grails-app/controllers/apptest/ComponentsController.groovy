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
import goowee.elements.contents.ContentBlank

class ComponentsController implements ElementsController {

    def index() {
        def c = createContent(ContentBlank)

        Header modalHeader = c.addComponent(Header, 'modalHeader', [
            text: 'Open this page in a modal',
        ])
        modalHeader.addNextButton(
            action: 'index',
            modal: true,
            text: 'Open in modal',
            icon: 'fa-window-maximize',
        )

        Header nextHeader = c.addComponent(Header, 'headerWithNextButton', [
            text: 'Header with nextButton',
            icon: 'fa-circle-info',
        ])
        nextHeader.addNextButton(action: 'index')

        Header backHeader = c.addComponent(Header, 'headerWithBackButton', [
            text: 'Header with backButton',
            icon: 'fa-circle-info',
        ])
        backHeader.addBackButton()

        Header bothHeader = c.addComponent(Header, 'headerWithBothButtons', [
            text: 'Header with both buttons',
            icon: 'fa-circle-info',
        ])
        bothHeader.addBackButton()
        bothHeader.addNextButton(action: 'index')

        ComponentsShowcase.addToContent(c, linkPublicResource('images/apple_small.png'))

        display content: c
    }
}
