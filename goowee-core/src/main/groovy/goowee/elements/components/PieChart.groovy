/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License");
 * you may not use this file except in compliance with the
 * License. You may obtain a copy of the License at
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

import groovy.transform.CompileStatic

/**
 * Chart component configured to render data as a pie chart.
 *
 * @author Gianluca Sartori
 * @author Francesco Piceghello
 */

@CompileStatic
class PieChart extends Chart {

    /**
     * Creates a pie chart with the supplied chart data and component properties.
     * The chart container is configured with eight rows.
     *
     * @param args chart data and component properties; see {@link Chart#Chart(Map)}
     */
    PieChart(Map args) {
        super(args)

        containerSpecs.rows = 8
    }

}
