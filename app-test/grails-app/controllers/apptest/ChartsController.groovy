///*
// * Copyright 2021 the original author or authors.
// * Licensed under the Apache License, Version 2.0 (the "License");
// * you may not use this file except in compliance with the License.
// *
// * You may obtain a copy of the License at
// * http://www.apache.org/licenses/LICENSE-2.0
// *
// * Unless required by applicable law or agreed to in writing, software
// * distributed under the License is distributed on an "AS IS" BASIS,
// * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// * See the License for the specific language governing permissions and
// * limitations under the License.
// */
package apptest

import goowee.elements.components.BarChart
import goowee.elements.components.DoughnutChart
import goowee.elements.components.LineChart
import goowee.elements.components.PieChart
import goowee.elements.contents.ContentForm
import goowee.elements.ElementsController

class ChartsController implements ElementsController {

    def index() {
        def c = createContent(ContentForm)
        c.header.removeNextButton()
        c.form.with {
            addField(
                    class: BarChart,
                    id: 'barChart',
                    labels: ['FIAT', 'BMW', 'AUDI'],
                    values: [100, 133, 167],
                    colors: ['rgba(200, 0, 0, 0.6)', 'rgba(0, 200, 0, 0.6)', 'rgba(0, 0, 200, 0.6)'],
                    cols: 6,
            )
            addField(
                    class: PieChart,
                    id: 'pieChart',
                    labels: ['FIAT', 'BMW', 'AUDI'],
                    values: [100, 133, 167],
                    colors: ['rgba(200, 0, 0, 0.6)', 'rgba(0, 200, 0, 0.6)', 'rgba(0, 0, 200, 0.6)'],
                    cols: 6,
            )
            addField(
                    class: LineChart,
                    id: 'lineChart',
                    labels: ['Jan', 'Feb', 'Mar'],
                    values: [100, 133, 167],
                    colors: ['rgba(200, 0, 0, 0.6)'],
                    cols: 6,
            )
            addField(
                    class: DoughnutChart,
                    id: 'doughnutChart',
                    labels: ['FIAT', 'BMW', 'AUDI'],
                    values: [100, 133, 167],
                    colors: ['rgba(200, 0, 0, 0.6)', 'rgba(0, 200, 0, 0.6)', 'rgba(0, 0, 200, 0.6)'],
                    cols: 6,
            )
        }

        display content: c
    }

}
