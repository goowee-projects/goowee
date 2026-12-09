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
import goowee.elements.components.ImageFitWidth
import goowee.elements.components.Form
import goowee.elements.components.Grid
import goowee.elements.components.Image
import goowee.elements.components.Label
import goowee.elements.controls.NumberField
import goowee.elements.controls.TextField
import goowee.elements.style.TextAlign

class GridController implements ElementsController {

    def index() {
        def c = createContent()
        c.header.addNextButton(
            action: 'index',
            modal: true,
            text: 'Open in modal',
            icon: 'fa-window-maximize',
        )

        Grid grid = c.addComponent(Grid)
        grid.xs = 12
        grid.sm = 6
        grid.lg = 3

        for (i in 1..4) {
            def col = grid.addColumn(lg: i == 4 ? 12 : i * 2)
            def form = col.addComponent(Form, "form${i}")
            form.with {
                addField(
                    class: TextField,
                    id: "text${i}",
                    cols: 6,
                )
                addField(
                    class: NumberField,
                    id: "number${i}",
                    cols: 6,
                )
            }
        }

        def grid2 = c.addComponent(Grid, "grid2")
        grid2.setBreakpoints()
        grid2.xs = 6
        grid2.backgroundColor = c.primaryBackgroundColor
        grid2.textColor = c.primaryTextColor
        grid2.spacing = 4
        grid2.tag = true

        List<String> imageNames = [
            'apple_small.png',
            'banana_small.png',
            'kiwi_small.gif',
            'lime_small.jpg',
            'grapes_small.jpg',
        ]

        for (i in 1..imageNames.size()) {
            def itemGrid = grid2.addColumn(
                onClick: 'onClickGridColumn',
                backgroundColor: c.secondaryBackgroundColor,
            ).addComponent(
                class: Grid,
                id: "itemGrid${i}",
                spacing: 2,
            )

            itemGrid.addColumn(
                backgroundColor: c.secondaryBackgroundColor,
                cols: 12,
                colsSmall: 12,
                rows: 3,
            ).addComponent(
                class: Image,
                id: "image${i}",
                image: linkPublicResource("images/${imageNames[i - 1]}"),
                fitWidth: ImageFitWidth.MIDDLE,
                keepAspectRatio: true,
            )

            itemGrid.addColumn(
                backgroundColor: c.secondaryBackgroundColor,
                textColor: c.secondaryTextColor,
                cols: 12,
                colsSmall: 12,
            ).addComponent(
                class: Label,
                id: "label${i}",
                text: "Label ${i}",
                textAlign: TextAlign.CENTER,
                cssClass: 'd-block',
            )
        }

        display content: c
    }

    def onClickGridColumn() {
        def c = createContent()
        display content: c, modal: true
    }
}
