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

import goowee.commons.utils.FileUtils
import goowee.application.GooweeApplication
import goowee.elements.LinkGeneratorAware
import goowee.security.SecurityService
import grails.gorm.multitenancy.CurrentTenant
import groovy.util.logging.Slf4j

@Slf4j
@CurrentTenant
class PrintingService implements LinkGeneratorAware {

    GooweeApplication gooweeApplication
    SecurityService securityService
    PrintingPrintService printingPrintService

    void tenantInstall() {
        securityService.createAuthority('ROLE_PRINT_MANAGER')
        FileUtils.createDirectory(printingPrintService.tenantPrintQueueDirectory)
    }

    void registerFeatures() {
        gooweeApplication.registerPrettyPrinter(TPrintingAgent, '${it.name}')
        gooweeApplication.registerPrettyPrinter(TPrintingPrinter, '${it.name}${it.description ? " - " + it.description : ""}')

        gooweeApplication.registerFeature(
                controller: 'printing',
                authorities: ['ROLE_PRINT_MANAGER'],
                order: 8999999,
        )
        gooweeApplication.registerFeature(
                parent: 'printing',
                controller: 'printingPrinter',
                icon: 'fa-print',
                authorities: ['ROLE_PRINT_MANAGER'],
        )
    }
}
