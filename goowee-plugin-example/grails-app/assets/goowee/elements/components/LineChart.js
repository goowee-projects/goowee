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
class LineChart extends Component {
    static finalize($element, $root) {
        let properties = Component.getProperties($element);
        let canvas = $element.find('canvas')[0];
        let color = properties.colors[0];

        new Chart(canvas, {
            type: 'line',
            options: {
                maintainAspectRatio: false,
                events: ['mousemove', 'touchstart'],
                plugins: {
                    legend: {
                        display: false,
                    },
                },
            },
            data: {
                labels: properties.labels,
                datasets: [{
                    label: '',
                    data: properties.values,
                    borderColor: color,
                    backgroundColor: color,
                    fill: false,
                    tension: 0.1,
                }],
            }
        });
    }
}

Component.register(LineChart);
