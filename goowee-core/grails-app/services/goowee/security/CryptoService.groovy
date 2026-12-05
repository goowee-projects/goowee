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
package goowee.security

import goowee.application.GooweeApplication
import goowee.commons.utils.CryptoUtils
import goowee.tenant.TenantService
import grails.gorm.multitenancy.CurrentTenant
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j

/**
 * Manages the tenant-specific AES key and uses it to encrypt and decrypt values.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@CompileStatic
class CryptoService {

    GooweeApplication gooweeApplication
    TenantService tenantService

    /**
     * Generates and stores an AES key for the current tenant.
     */
    @CurrentTenant
    void tenantInstall() {
        String tenantId = tenantService.currentTenantId
        byte[] password = CryptoUtils.generateAESKey()
        CryptoUtils.saveAESKey(password, tenantAESKeyPathname)
        gooweeApplication.setAttribute(getTenantAESKeyAttributeName(tenantId), password)
    }

    /**
     * Loads the current tenant's persisted AES key into the application attributes.
     */
    @CurrentTenant
    void tenantInit() {
        String tenantId = tenantService.currentTenantId
        byte[] password = CryptoUtils.loadAESKey(tenantAESKeyPathname)
        gooweeApplication.setAttribute(getTenantAESKeyAttributeName(tenantId), password)
    }

    /**
     * Encrypts a value using the current tenant's AES key.
     *
     * @param value plaintext value to encrypt
     * @return encrypted value
     */
    @CurrentTenant
    String encrypt(String value) {
        return CryptoUtils.encrypt(value, getTenantAESKey())
    }

    /**
     * Decrypts a value using the current tenant's AES key.
     *
     * @param encryptedValue value to decrypt
     * @return decrypted plaintext value
     */
    @CurrentTenant
    String decrypt(String encryptedValue) {
        return CryptoUtils.decrypt(encryptedValue, getTenantAESKey())
    }

    /**
     * Returns the AES key loaded for the current tenant.
     *
     * @return current tenant's AES key
     */
    @CurrentTenant
    byte[] getTenantAESKey() {
        return gooweeApplication.getAttribute(getTenantAESKeyAttributeName(tenantService.currentTenantId)) as byte[]
    }

    /**
     * Builds the private file path used to persist the current tenant's AES key.
     *
     * @return AES key file path
     */
    private String getTenantAESKeyPathname() {
        return tenantService.privateDir + gooweeApplication.applicationName + '.key'
    }

    /**
     * Builds the application attribute name used to cache a tenant's AES key.
     *
     * @param tenantId tenant identifier
     * @return tenant-specific AES key attribute name
     */
    private String getTenantAESKeyAttributeName(String tenantId) {
        return tenantId.toUpperCase() + '_TENANT_AES_KEY'
    }
}
