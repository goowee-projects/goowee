/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.printing


import grails.gorm.MultiTenant
import org.grails.datastore.gorm.GormEntity

import java.time.LocalDateTime

class TPrintingPrinter implements GormEntity, MultiTenant<TPrintingPrinter> {

    Long id

    String name
    String description
    Boolean defaultPrinter
    LocalDateTime dateConnected
    String roleGroup
    Boolean enabled
    Boolean online

    Float width
    Float height
    Float leftMargin
    Float topMargin
    Integer rotation
    Integer orientation

    Float getWidth() {
        return width ?: PrinterFormat.DEFAULT_WIDTH
    }

    Float getHeight() {
        return height ?: PrinterFormat.DEFAULT_HEIGHT
    }

    Float getLeftMargin() {
        return leftMargin ?: PrinterFormat.DEFAULT_LEFT
    }

    Float getTopMargin() {
        return topMargin ?: PrinterFormat.DEFAULT_TOP
    }

    Integer getRotation() {
        return rotation == null ? PrinterFormat.DEFAULT_ROTATION : rotation
    }

    Integer getOrientation() {
        return orientation == null ? PrinterFormat.DEFAULT_ORIENTATION : orientation
    }

    TPrintingAgent printingAgent
    static belongsTo = [
            printingAgent: TPrintingAgent,
    ]

    static constraints = {
        name unique: ['printingAgent'], nullable: false
        printingAgent nullable: false
    }

}
