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
import goowee.elements.components.Form
import goowee.elements.components.Grid
import goowee.elements.components.GridColumn
import goowee.elements.components.Header
import goowee.elements.components.Table
import goowee.elements.contents.ContentBlank
import goowee.elements.controls.Checkbox
import goowee.elements.controls.TextField

class ComponentsAlignController implements ElementsController {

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

        Grid grid = c.addComponent(Grid)
        grid.setBreakpoints(12, 6, 6, 6, 6, 6)

        GridColumn tableColumn = grid.addColumn()
        Table table = tableColumn.addComponent(Table, 'table', [rowActions: false])
        table.columns = ['name', 'value']
        table.body = [[name: 'First row', value: '1'], [name: 'Second row', value: '2']]
        table.title.text = 'Table header'
        table.title.icon = 'fa-circle-info'
        table.title.display = true

        GridColumn formColumn = grid.addColumn()
        Form form = formColumn.addComponent(Form, 'form')
        form.addField(
            class: Header,
            id: 'formHeader',
            text: 'Form header',
            icon: 'fa-circle-info',
            squeeze: true,
        )
        form.addField(
            class: TextField,
            id: 'name',
            defaultValue: 'Example value',
        )
        form.addField(
            class: Checkbox,
            id: 'enabled',
            text: 'Enabled',
        )

        display content: c
    }
}
