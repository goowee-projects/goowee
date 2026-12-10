/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to you under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.elements.components

import goowee.elements.ElementsException
import goowee.elements.core.Component
import goowee.elements.core.Control
import grails.util.GrailsWebMockUtil
import org.springframework.web.context.request.RequestContextHolder
import spock.lang.Specification

class FormSpec extends Specification {

    static class TestControl extends Control {

        String placeholder

        TestControl(Map args) {
            super(args)
            placeholder = args.placeholder ?: ''
        }

    }

    static class TestComponent extends Component {

        String title

        TestComponent(Map args) {
            super(args)
            title = args.title ?: ''
        }

    }

    static class TestMultilineComponent extends Component {

        TestMultilineComponent(Map args) {
            super(args)
            containerSpecs.multiline = true
        }

    }

    def setup() {
        GrailsWebMockUtil.bindMockWebRequest()
    }

    def cleanup() {
        RequestContextHolder.resetRequestAttributes()
    }

    void configuresControlAndField() {
        given:
        Form form = new Form(id: 'form')
        TestControl configuredControl
        FormField configuredField

        when:
        FormField field = form.addField(TestControl, 'name') { TestControl control, FormField wrapper ->
            control.placeholder = 'Full name'
            control.defaultValue = 'Jane Doe'
            wrapper.label = 'Name'
            wrapper.help = 'Enter first and last name'
            wrapper.cols = 6

            configuredControl = control
            configuredField = wrapper
        }

        then:
        field.is(configuredField)
        field.component.is(configuredControl)
        form.getControl('name').is(configuredControl)
        configuredControl.placeholder == 'Full name'
        configuredControl.value == 'Jane Doe'
        field.label == 'Name'
        field.help == 'Enter first and last name'
        field.cols == ' col-sm-6 col-6'
    }

    void supportsComponents() {
        given:
        Form form = new Form(id: 'form')

        when:
        FormField field = form.addField(TestComponent, 'summary') { TestComponent component, FormField wrapper ->
            component.title = 'Summary'
            wrapper.displayLabel = false
        }

        then:
        field.component instanceof TestComponent
        form.getComponent('summary').is(field.component)
        (field.component as TestComponent).title == 'Summary'
        !field.displayLabel
    }

    void 'rejects tables because their filters cannot be nested in a form'() {
        given:
        Form form = new Form(id: 'form')

        when:
        form.addField(class: Table, id: 'table')

        then:
        ElementsException exception = thrown()
        RequestContextHolder.resetRequestAttributes()
        exception.message ==
            'A Table must be added directly to the Content because its filter form cannot be nested inside another Form.'
        form.getComponent('table') == null
    }

    void preservesExplicitSqueezeSetting() {
        given:
        Form form = new Form(id: 'form')

        when:
        FormField field = form.addField(class: Header, id: 'header', squeeze: false)

        then:
        !(field.component as Header).squeeze
    }

    void exposesMultilineRowSizingAsCssStyle() {
        given:
        Form form = new Form(id: 'form')

        when:
        FormField field = form.addField(class: TestMultilineComponent, id: 'notes', rows: 5)

        then:
        field.rowsCssStyle == ' height: calc(1rem * 3 * 5);'
    }

    void 'applies a one row height for aligned fit width images'() {
        given:
        Form form = new Form(id: 'form')

        when:
        FormField field = form.addField(class: Image, id: 'image', fit: ImageFit.WIDTH_BOTTOM, rows: 1)

        then:
        field.rowsCssStyle == ' height: calc(1rem * 3 * 1);'
    }

    void 'applies a one row height for fit height images'() {
        given:
        Form form = new Form(id: 'form')

        when:
        FormField field = form.addField(class: Image, id: 'image', fit: ImageFit.HEIGHT_CENTER, rows: 1)

        then:
        field.rowsCssStyle == ' height: calc(1rem * 3 * 1);'
    }

}
