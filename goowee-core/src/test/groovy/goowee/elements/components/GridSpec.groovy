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

import grails.converters.JSON
import grails.util.GrailsWebMockUtil
import groovy.json.JsonSlurper
import org.grails.web.converters.marshaller.json.MapMarshaller
import org.springframework.web.context.request.RequestContextHolder
import spock.lang.Specification

class GridSpec extends Specification {

    def setup() {
        GrailsWebMockUtil.bindMockWebRequest()
    }

    def cleanup() {
        RequestContextHolder.resetRequestAttributes()
    }

    void 'defaults card styling to false'() {
        expect:
        new Grid(id: 'grid').card == false
    }

    void 'uses the grid foreground as the default background for card columns'() {
        given:
        Grid grid = new Grid(id: 'grid', card: true)

        when:
        GridColumn column = grid.addColumn()

        then:
        grid.card
        column.backgroundColor == grid.mainForegroundColor
    }

    void 'configures a click event on a grid column'() {
        given:
        Grid grid = new Grid(id: 'grid')

        when:
        GridColumn column = grid.addColumn(id: 'summary', onClick: 'onClickSummary')

        then:
        column.hasEvent('click')
        column.getEvent('click').action == 'onClickSummary'
        column.getEvent('click').submit == ['summary']
    }

    void 'serializes skip focus for a grid column'() {
        given:
        Grid grid = new Grid(id: 'grid')
        GridColumn column = grid.addColumn(id: 'summary', skipFocus: true)
        JSON.createNamedConfig('grid-spec', { config ->
            config.registerObjectMarshaller(new MapMarshaller())
        })

        when:
        Map properties = JSON.use('grid-spec', {
            new JsonSlurper().parseText(column.propertiesAsJSON)
        }) as Map

        then:
        properties.skipFocus == true
    }

    void configuresLayoutOnColumnsAndAddsComponentsInSequence() {
        given:
        Grid grid = new Grid(id: 'grid')

        when:
        GridColumn column = grid.addColumn(
            onClick: 'onClickNotes',
            cols: 6,
            colsSmall: 4,
            rows: 5,
        )
        Label label = column.addComponent(
            class: Label,
            id: 'notes',
            text: 'Notes',
        ) as Label
        column.addComponent(class: Label, id: 'title', text: 'Notes')

        then:
        column.components*.id == ['notes', 'title']
        column.getComponent('notes').is(label)
        column.getComponent('title') instanceof Label
        column.sm == 6
        column.xs == 4
        column.rowsCssStyle == 'height: calc(1rem * 3 * 5);'
        column.getEvent('click').action == 'onClickNotes'
    }

    void 'ignores column rows for a full width image'() {
        given:
        Grid grid = new Grid(id: 'grid')

        when:
        GridColumn column = grid.addColumn(rows: 5)
        column.addComponent(class: Image, id: 'image', fit: ImageFit.WIDTH_FULL)

        then:
        column.rowsCssStyle == ''
    }

    void 'applies a one row height for aligned fit width images'() {
        given:
        Grid grid = new Grid(id: 'grid')

        when:
        GridColumn column = grid.addColumn(rows: 1)
        column.addComponent(class: Image, id: 'image', fit: ImageFit.WIDTH_MIDDLE)

        then:
        column.rowsCssStyle == 'height: calc(1rem * 3 * 1);'
    }

    void 'applies a one row height for fit height images'() {
        given:
        Grid grid = new Grid(id: 'grid')

        when:
        GridColumn column = grid.addColumn(rows: 1)
        column.addComponent(class: Image, id: 'image', fit: ImageFit.HEIGHT_CENTER)

        then:
        column.rowsCssStyle == 'height: calc(1rem * 3 * 1);'
    }

}
