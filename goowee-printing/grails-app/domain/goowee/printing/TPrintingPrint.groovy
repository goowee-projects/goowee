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

class TPrintingPrint implements GormEntity, MultiTenant<TPrintingPrint> {

    Long id

    LocalDateTime dateCreated
    Integer quantity
    Boolean printed

    PrintingPrintType type
    String filename     // Name of the file to print (.pdf or .csv or other format depending on the type)
    String template     // Template to use to let the agent generate the print if type is not 'PDF'

    TPrintingPrinter printer
    static belongsTo = [
            printer: TPrintingPrinter,
    ]

    static constraints = {
        quantity nullable: false
        printed nullable: false
        type nullable: false
        filename nullable: false
        printer nullable: false
    }

}
