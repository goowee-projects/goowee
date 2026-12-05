/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.elements.components

import goowee.elements.core.Component
import groovy.transform.CompileStatic

/**
 * Base component for charts that serialize values, labels, and colors for rendering.
 *
 * @author Gianluca Sartori
 * @author Francesco Piceghello
 */

@CompileStatic
abstract class Chart extends Component {

    /** Chart data values. */
    List values

    /** Labels corresponding to chart values. */
    List labels

    /** Colors corresponding to chart values. */
    List colors

    /**
     * Creates a chart component using the supplied data and display options.
     * Missing values, labels, and colors default to empty lists.
     *
     * @param args component properties, including optional {@code values}, {@code labels}, and {@code colors}
     */
    Chart(Map args) {
        super(args)

        viewPath = '/goowee/elements/components/'

        values = args.values as List ?: []
        labels = args.labels as List ?: []
        colors = args.colors as List ?: []

        containerSpecs.multiline = true
    }

    /**
     * Serializes the chart data together with additional component properties as JSON.
     *
     * @param properties additional properties to include or override
     * @return JSON representation of this chart's properties
     */
    @Override
    String getPropertiesAsJSON(Map properties = [:]) {
        Map thisProperties = [
            values: values,
            labels: labels,
            colors: colors,
        ]

        return super.getPropertiesAsJSON(thisProperties + properties)
    }

}
