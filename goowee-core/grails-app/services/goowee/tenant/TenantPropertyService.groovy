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
package goowee.tenant

import goowee.application.PropertyService
import goowee.application.PropertyType
import goowee.commons.utils.StringUtils
import goowee.elements.style.GuiStyle
import goowee.security.CryptoService
import goowee.utils.EnvUtils
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j

/**
 * Installs, caches, validates, and accesses configuration properties scoped to the current tenant.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@CurrentTenant
@CompileStatic
class TenantPropertyService extends PropertyService {

    CryptoService cryptoService
    TenantService tenantService

    /**
     * Installs the default tenant properties for logging, shell layout, typography, and colors.
     */
    void tenantInstall() {
        // Logs
        setBoolean('LOG_ERROR', EnvUtils.isDevelopment())
        setBoolean('LOG_DEBUG', EnvUtils.isDevelopment())
        setBoolean('LOG_TRACE', false)

        // System
        setString('SHELL_URL_MAPPING', '/shell')

        // GUI icons style (Font Awesome)
        setString('ICON_STYLE', 'fa-solid', 'fa-solid')
        // See: /assets/goowee/libs/FONTAWESOME-README.TXT, use one of:
        // fa-solid, fa-regular, fa-light, fa-thin, fa-duotone, fa-brand
        // Other
        setNumber('FONT_SIZE', 14, 14)
        setNumber('MOBILE_FONT_SIZE', 16, 16)
        setString('GUI_STYLE', GuiStyle.ROUNDED as String)

        // Colors
        setString('MAIN_TEXT_COLOR', '#333030', '#333030')
        setString('MAIN_BACKGROUND_COLOR', '#f4f1f1', '#f4f1f1')
        setString('MAIN_FOREGROUND_COLOR', '#ffffff', '#ffffff')
        setString('FRAME_TEXT_COLOR', '#f4f1f1', '#f4f1f1')
        setString('FRAME_BACKGROUND_COLOR', '#333030', '#333030')
        setString('PRIMARY_TEXT_COLOR', '#ffffff', '#ffffff')
        setString('PRIMARY_BACKGROUND_COLOR', '#255aa8', '#255aa8')
        setNumber('PRIMARY_BACKGROUND_COLOR_ALPHA', 0.4, 0.4)
        setString('SECONDARY_TEXT_COLOR', '#ffffff', '#ffffff')
        setString('SECONDARY_BACKGROUND_COLOR', '#4C4141', '#4C4141')
        setString('INDICATOR_COLOR', '#c04c48', '#c04c48')
    }

    /**
     * Encrypts and stores a tenant password property.
     *
     * @param name property name
     * @param value plaintext password value
     */
    @Transactional
    void setPassword(String name, String value) {
        String encryptedValue = cryptoService.encrypt(value)
        setValue(PropertyType.PASSWORD, name, encryptedValue, null)
    }

    /**
     * Reads and decrypts a tenant password property.
     *
     * @param name property name
     * @param reload whether to reload the property instead of using the tenant cache
     * @return decrypted password, or an empty string when the property has no value
     */
    String getPassword(String name, Boolean reload = false) {
        String encryptedValue = getValue(PropertyType.PASSWORD, name, reload) as String ?: ''
        return cryptoService.decrypt(encryptedValue)
    }

    /**
     * Builds a tenant property query filtered by ID, name, type, validation state, or search text.
     * Asterisks in the search text are treated as SQL-style wildcards.
     *
     * @param filters property filter values
     * @return matching tenant property criteria
     */
    @CompileDynamic
    DetachedCriteria<TTenantProperty> buildQuery(Map filters) {
        def query = TTenantProperty.where {}

        if (filters) {
            if (filters.id != null) query = query.where { id == filters.id }
            if (filters.name != null) query = query.where { name == filters.name }
            if (filters.type) query = query.where { type == filters.type }
            if (filters.validation != null) query = query.where { validation != '' }
            if (filters.find) {
                String search = filters.find.replaceAll('\\*', '%')
                query = query.where {
                    true
                        || name =~ "%${search}%"
                        || string =~ "%${search}%"
                        || stringDefault =~ "%${search}%"
                        || filename =~ "%${search}%"
                        || filenameDefault =~ "%${search}%"
                        || directory =~ "%${search}%"
                        || directoryDefault =~ "%${search}%"
                        || url =~ "%${search}%"
                        || urlDefault =~ "%${search}%"
                }
            }
        }

        return query
    }

    /**
     * Finds a tenant property by ID and refreshes it from persistent storage.
     *
     * @param id property identifier
     * @return matching property, or {@code null} if none exists
     */
    TTenantProperty get(Serializable id) {
        Map fetch = [:]
        TTenantProperty p = buildQuery(id: id).get(fetch: fetch)
        if (p) p.refresh()
        return p
    }

    /**
     * Finds a tenant property by name and refreshes it from persistent storage.
     *
     * @param name property name
     * @return matching property, or {@code null} if none exists
     */
    TTenantProperty getByName(String name) {
        Map fetch = [:]
        TTenantProperty p = buildQuery(name: name).get(fetch: fetch)
        if (p) p.refresh()
        return p
    }

    /**
     * Lists tenant properties matching the supplied filters.
     *
     * @param filterParams property filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching tenant properties
     */
    List<TTenantProperty> list(Map filterParams = [:], Map fetchParams = [:]) {
        def query = buildQuery(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Counts tenant properties matching the supplied filters.
     *
     * @param filters property filters
     * @return number of matching properties
     */
    Number count(Map filters = [:]) {
        def query = buildQuery(filters)
        return query.count()
    }

    /**
     * Creates and persists a tenant property.
     *
     * @param args property fields; {@code failOnError} defaults to {@code false}
     * @return the created property
     */
    @Transactional
    private TTenantProperty create(Map args) {
        if (args.failOnError == null) args.failOnError = false
        TTenantProperty obj = new TTenantProperty(args)
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Updates and persists a tenant property.
     *
     * @param args property ID and updated fields; {@code failOnError} defaults to {@code false}
     * @return the updated property
     */
    @Transactional
    @CompileDynamic
    @Requires({ args.id })
    private TTenantProperty update(Map args) {
        if (args.failOnError == null) args.failOnError = false

        TTenantProperty obj = get(args.id)
        obj.properties = args
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Persists a typed tenant property, updates the in-memory cache, invokes any registered
     * change callback, and validates tenant properties.
     *
     * @param type property value type
     * @param name property name
     * @param value value to store
     * @param defaultValue default value to store for non-password properties
     * @param validation optional validation message or result to persist
     */
    @Override
    @Transactional
    void setValue(PropertyType type, String name, Object value, Object defaultValue = null, String validation = null) {
        TTenantProperty property = getByName(name)
        String typeName = StringUtils.screamingSnakeToCamel(type as String)
        String typeNameDefault = typeName + 'Default'

        Object oldValue = null

        if (property) {
            oldValue = property[typeName]
            Map updatedProperty = [
                id        : property.id,
                (typeName): value,
                validation: validation ?: property.validation,
            ]
            if (type != PropertyType.PASSWORD) {
                updatedProperty[typeNameDefault] = defaultValue ?: property[typeNameDefault]
            }
            update(updatedProperty)


        } else {
            Map newProperty = [
                name      : name,
                type      : type,
                (typeName): value,
                validation: validation,
            ]
            if (type != PropertyType.PASSWORD) {
                newProperty[typeNameDefault] = defaultValue
            }
            create(newProperty)
        }

        String tenantId = tenantService.currentTenantId
        if (!inMemoryProperties[tenantId]) inMemoryProperties[tenantId] = [:] as Map
        inMemoryProperties[tenantId][name] = value

        if (onChangeRegistry[name]) {
            log.info "'${tenantId.toUpperCase()}' TENANT - Property changed '$name' = '$value'"
            onChangeRegistry[name].call(oldValue, value, defaultValue)
        }

        validateAll()
    }

    /**
     * Reads a typed tenant property, using the in-memory cache unless a reload is requested.
     *
     * @param type property value type
     * @param name property name
     * @param reload whether to bypass the in-memory cache
     * @return property value, or {@code null} if the property does not exist
     */
    @Override
    Object getValue(PropertyType type, String name, Boolean reload = false) {
        String tenantId = tenantService.currentTenantId
        if (inMemoryProperties[tenantId] && inMemoryProperties[tenantId].containsKey(name) && !reload) {
            return inMemoryProperties[tenantId][name]
        }

        String typeName = StringUtils.screamingSnakeToCamel(type as String)
        TTenantProperty property = getByName(name)
        if (!property) {
            return null
        }

        Object value = property[typeName]

        if (!inMemoryProperties[tenantId]) inMemoryProperties[tenantId] = [:] as Map
        inMemoryProperties[tenantId][name] = value

        return value
    }

    /**
     * Revalidates all tenant filename, directory, and URL properties and persists their validation state.
     */
    void validateAll() {
        List<TTenantProperty> properties = list()
        for (property in properties) {
            switch (property.type as PropertyType) {
                case PropertyType.FILENAME:
                    def validation = validateFilename(property.filename)
                    update(id: property.id, validation: validation)
                    break

                case PropertyType.DIRECTORY:
                    def validation = validateDirectory(property.directory)
                    update(id: property.id, validation: validation)
                    break

                case PropertyType.URL:
                    def validation = validateUrl(property.url)
                    update(id: property.id, validation: validation)
                    break
            }
        }
    }

    /**
     * Deletes a tenant property if it exists.
     *
     * @param id property identifier
     */
    @Transactional
    void delete(Serializable id) {
        TTenantProperty obj = get(id)
        if (obj) {
            obj.delete(flush: true)
        }
    }
}
