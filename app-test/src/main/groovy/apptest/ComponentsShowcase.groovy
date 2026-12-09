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

import goowee.elements.components.*
import goowee.elements.controls.*
import goowee.elements.core.Component
import goowee.elements.style.TextAlign

class ComponentsShowcase {

    private static final List<Map> COMPONENTS = [
        [class: Header, id: 'header', label: 'Header', args: [text: 'Header']],
        [class: Button, id: 'button', label: 'Button', args: [text: 'Button']],
        [class: Form, id: 'formExample', label: 'Form', args: [autofocus: false]],
        [class: Grid, id: 'grid', label: 'Grid', args: [:]],
        [class: BarChart, id: 'barChart', label: 'Bar chart', args: [labels: ['A', 'B', 'C'], values: [12, 19, 8], colors: ['#0d6efd', '#198754', '#ffc107']]],
        [class: DoughnutChart, id: 'doughnutChart', label: 'Doughnut chart', args: [labels: ['A', 'B', 'C'], values: [12, 19, 8], colors: ['#0d6efd', '#198754', '#ffc107']]],
        [class: LineChart, id: 'lineChart', label: 'Line chart', args: [labels: ['A', 'B', 'C'], values: [12, 19, 8], colors: ['#0d6efd']]],
        [class: PieChart, id: 'pieChart', label: 'Pie chart', args: [labels: ['A', 'B', 'C'], values: [12, 19, 8], colors: ['#0d6efd', '#198754', '#ffc107']]],
        [class: Image, id: 'image', label: 'Image', args: [fitWidth: ImageFitWidth.FULL]],
        [class: Label, id: 'label', label: 'Label', args: [text: 'Label']],
        [class: Link, id: 'link', label: 'Link', args: [text: 'Link', path: '/']],
        [class: Table, id: 'table', label: 'Table', args: [rowActions: false]],
        [class: Timer, id: 'timer', label: 'Timer', args: [text: 'Timer', enabled: false]],
    ]

    private static final List<Map> CONTROLS = [
        [class: Checkbox, id: 'checkbox', label: 'Checkbox', args: [text: 'Checkbox']],
        [class: DateField, id: 'dateField', label: 'Date field', args: [:]],
        [class: DateTimeField, id: 'dateTimeField', label: 'Date time field', args: [:]],
        [class: EmailField, id: 'emailField', label: 'Email field', args: [:]],
        [class: HiddenField, id: 'hiddenField', label: 'Hidden field', args: [value: 'Hidden value']],
        [class: MoneyField, id: 'moneyField', label: 'Money field', args: [:]],
        [class: MonthField, id: 'monthField', label: 'Month field', args: [:]],
        [class: MultipleCheckbox, id: 'multipleCheckbox', label: 'Multiple checkbox', args: [optionsFromList: ['One', 'Two', 'Three']]],
        [class: NumberField, id: 'numberField', label: 'Number field', args: [value: 42]],
        [class: PasswordField, id: 'passwordField', label: 'Password field', args: [:]],
        [class: ProgressBar, id: 'progressBar', label: 'Progress bar', args: [value: 65]],
        [class: QuantityField, id: 'quantityField', label: 'Quantity field', args: [:]],
        [class: Select, id: 'select', label: 'Select', args: [optionsFromList: ['One', 'Two', 'Three']]],
        [class: TelephoneField, id: 'telephoneField', label: 'Telephone field', args: [:]],
        [class: TextField, id: 'textField', label: 'Text field', args: [value: 'Text']],
        [class: Textarea, id: 'textarea', label: 'Textarea', args: [value: 'Textarea']],
        [class: TimeField, id: 'timeField', label: 'Time field', args: [:]],
        [class: Upload, id: 'upload', label: 'Upload', args: [:]],
        [class: UrlField, id: 'urlField', label: 'URL field', args: [:]],
    ]

    static void addToContent(Component content, String imageUrl) {
        COMPONENTS.each { Map example ->
            Component component = content.addComponent(example['class'] as Class, example.id as String, new LinkedHashMap(example.args as Map)) as Component
            configure(component, example, imageUrl)

            if (example.id == 'grid') {
                addGridWithForms(content)
                addGridWithNestedGrids(content, imageUrl)
                addGridWithImages(content, imageUrl)
            }
        }

        CONTROLS.each { Map example ->
            content.addComponent(example['class'] as Class, example.id as String, new LinkedHashMap(example.args as Map))
        }
    }

    static void addToForm(Form form, String imageUrl) {
        COMPONENTS.findAll { it['class'] != Form && it['class'] != Table && it['class'] != Grid }.each { Map example ->
            def field = form.addField([class: example['class'], id: example.id, label: example.label] + new LinkedHashMap(example.args as Map))
            configure(field.component as Component, example, imageUrl)
        }

        CONTROLS.each { Map example ->
            form.addField([class: example['class'], id: example.id, label: example.label] + new LinkedHashMap(example.args as Map))
        }
    }

    static void addTableToContent(Component content) {
        Map example = COMPONENTS.find { it['class'] == Table }
        Component table = content.addComponent(example['class'] as Class, example.id as String, new LinkedHashMap(example.args as Map)) as Component
        configure(table, example, null)
    }

    private static void configure(Component component, Map example, String imageUrl) {
        if (component in Form) {
            (component as Form).addField(class: TextField, id: 'formExampleText', value: 'Form component')
        } else if (component in Image) {
            (component as Image).image = imageUrl
        } else if (component in Grid) {
            Grid grid = component as Grid
            for (i in 1..8) {
                grid.addColumn(cols: 3).addComponent(Label, "gridLabel${i}", [text: "Grid column ${i}"])
            }
        } else if (component in Table) {
            (component as Table).with {
                columns = ['name', 'value']
                body = [[name: 'First row', value: '12'], [name: 'Second row', value: '24']]
            }
        }
    }

    private static void addGridWithForms(Component content) {
        Grid grid = addGrid(content, 'gridWithForms', 'Grid with forms')

        for (i in 1..8) {
            Form form = grid.addColumn(cols: 3).addComponent(Form, "gridForm${i}") as Form
            form.addField(class: TextField, id: "gridTextField${i}", label: "Text field ${i}", value: "Text field ${i}")
        }
    }

    private static void addGridWithImages(Component content, String imageUrl) {
        Grid grid = addGrid(content, 'gridWithImages', 'Grid with images', [tag: true])

        for (i in 1..8) {
            Image image = grid.addColumn(cols: 3).addComponent(Image, "gridImage${i}", [fitWidth: ImageFitWidth.FULL]) as Image
            image.image = imageUrl
        }
    }

    private static void addGridWithNestedGrids(Component content, String imageUrl) {
        Grid grid = addGrid(content, 'gridWithNestedGrids', 'Grid with nested grids', [tag: true, spacing: 3])

        for (i in 1..8) {
            Grid nestedGrid = grid.addColumn(cols: 3).addComponent(Grid, "nestedGrid${i}") as Grid

            Image image = nestedGrid.addColumn(cols: 12).addComponent(Image, "nestedGridImage${i}", [fitWidth: ImageFitWidth.FULL]) as Image
            image.image = imageUrl
            nestedGrid.addColumn(cols: 12).addComponent(Label, "nestedGridLabel${i}", [text: "Grid label ${i}", textAlign: TextAlign.CENTER])
        }
    }

    private static Grid addGrid(Component parent, String id, String label, Map args = [:]) {
        if (parent in Form) {
            Map fieldArgs = new LinkedHashMap(args ?: [:])
            fieldArgs.putAll([class: Grid, id: id, label: label])
            return (parent as Form).addField(fieldArgs).component as Grid
        }

        return parent.addComponent(Grid, id, args) as Grid
    }
}
