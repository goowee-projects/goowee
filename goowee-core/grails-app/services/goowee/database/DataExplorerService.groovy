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
package goowee.database

import goowee.commons.utils.SqlUtils
import goowee.elements.core.Elements
import goowee.tenant.TenantService
import goowee.types.CustomType
import goowee.types.Types
import grails.core.GrailsApplication
import grails.gorm.DetachedCriteria
import grails.gorm.MultiTenant

/**
 * Provides tenant-aware inspection and CRUD operations for GORM domain classes,
 * along with SQL execution against configured data sources.
 */
class DataExplorerService {

    GrailsApplication grailsApplication
    TenantService tenantService
    ConnectionSourceService connectionSourceService

    /**
     * Returns domain classes enabled for the selected tenant.
     * The default tenant exposes every registered domain class.
     *
     * @param tenantId tenant whose database should be inspected
     * @return fully qualified domain class names available to the tenant
     */
    List<String> getAvailableDomainClassNames(String tenantId) {
        List<String> domainClassNames = grailsApplication.domainClasses*.fullName
        if (tenantId == tenantService.defaultTenantId) {
            return domainClassNames
        }

        return grailsApplication.domainClasses.findAll { domainClass ->
            MultiTenant.isAssignableFrom(domainClass.clazz)
        }*.fullName
    }

    /**
     * Returns the constrained properties of a domain class, excluding properties whose type is a set.
     *
     * @param domainClass domain class to inspect
     * @return constrained property entries available for exploration
     */
    List getDomainProperties(Class domainClass) {
        List results = []
        for (Map.Entry entry in domainClass.constrainedProperties.entrySet()) {
            if (entry.value.property.propertyType !in Set) {
                results << entry
            }
        }
        return results
    }

    /**
     * Returns the names of the domain class's scalar columns, including {@code id}.
     * Properties whose type is a set are excluded.
     *
     * @param domainClass domain class to inspect
     * @return column names, beginning with {@code id}
     */
    List<String> getDomainColumns(Class domainClass) {
        List<String> results = ['id']
        for (Map.Entry entry in domainClass.constrainedProperties.entrySet()) {
            if (entry.value.property.propertyType !in Set) {
                results << entry.key.toString()
            }
        }
        return results
    }

    /**
     * Maps the domain class's scalar field names to themselves and includes the {@code id} field.
     * Properties whose type is a set are excluded.
     *
     * @param domainClass domain class to inspect
     * @return field names mapped to their display names
     */
    Map<String, String> getDomainFieldNames(Class domainClass) {
        Map<String, String> results = [id: 'id']
        for (Map.Entry entry in domainClass.constrainedProperties.entrySet()) {
            if (entry.value.property.propertyType !in Set) {
                results << [(entry.key): entry.key.toString()]
            }
        }
        return results
    }

    /**
     * Lists records for a domain class within a tenant, applying optional ID or text search filters.
     * Text searches match string properties and numeric searches match numeric properties; fetch
     * options are passed to the GORM query.
     *
     * @param tenantId tenant whose records should be queried
     * @param domainClass domain class to query
     * @param filterParams filters, including optional {@code id} and {@code find} values
     * @param fetchParams GORM list options such as sorting and pagination
     * @return a map containing the matching {@code records} and total {@code count}
     */
    Map listRecords(String tenantId, Class domainClass, Map filterParams, Map fetchParams) {
        Map result
        tenantService.withTenant(tenantId) {
            Number searchId = filterParams.id as Number
            String searchText = filterParams.find
            Number searchNumber
            try {
                searchNumber = filterParams.find as Long
            } catch (Exception ignore) {
                searchNumber = null
            }

            def query = new DetachedCriteria(domainClass).build {
                // Dynamic associations fetch
                for (property in getDomainProperties(domainClass)) {
                    Class propertyClass = property.value.property.propertyType
                    String propertyName = property.key

                    if (Elements.isDomainClass(propertyClass)) {
                        join propertyName
                    }
                }

                if (searchId) {
                    eq 'id', searchId
                }

                if (searchText) {
                    or {
                        for (property in getDomainProperties(domainClass)) {
                            Class propertyClass = property.value.property.propertyType
                            String propertyName = property.key

                            if (propertyClass in String) {
                                ilike propertyName, "%${searchText}%"

                            } else if (propertyClass in CustomType && Types.getValuePropertyType(propertyClass) == String) {
                                ilike propertyName + '.' + Types.getValuePropertyName(propertyClass), "%${searchText}%"

                            } else if (searchNumber && propertyClass in CustomType && Types.getValuePropertyType(propertyClass) == Number) {
                                eq propertyName + '.' + Types.getValuePropertyName(propertyClass), searchNumber

                            } else if (searchNumber && propertyClass in Number) {
                                eq propertyName, searchNumber
                            }
                        }
                    }
                }
            }

            result = [records: query.list(fetchParams), count: query.count()]
        }
        return result
    }

    /**
     * Retrieves a domain record by ID within the specified tenant.
     *
     * @param tenantId tenant whose records should be queried
     * @param domainClass domain class to query
     * @param id identifier of the record
     * @return the matching record, or {@code null} if none exists
     */
    Object getRecord(String tenantId, Class domainClass, Serializable id) {
        Object result
        tenantService.withTenant(tenantId) {
            result = domainClass.get(id)
        }
        return result
    }

    /**
     * Creates and saves a domain record with the supplied properties in a tenant transaction.
     *
     * @param tenantId tenant in which to create the record
     * @param domainClass domain class to instantiate
     * @param properties property values for the new record
     * @return the created domain record
     */
    Object createRecord(String tenantId, Class domainClass, Map properties) {
        Object result
        tenantService.withTenant(tenantId) {
            domainClass.withTransaction {
                result = domainClass.newInstance(properties)
                result.save(flush: true)
            }
        }
        return result
    }

    /**
     * Updates and saves a domain record within a tenant transaction.
     *
     * @param tenantId tenant containing the record
     * @param domainClass domain class to update
     * @param id identifier of the record
     * @param properties property values to apply
     * @return the updated domain record
     */
    Object updateRecord(String tenantId, Class domainClass, Serializable id, Map properties) {
        Object result
        tenantService.withTenant(tenantId) {
            domainClass.withTransaction {
                result = domainClass.get(id)
                result.properties = properties
                result.save(flush: true)
            }
        }
        return result
    }

    /**
     * Deletes a domain record by ID within a tenant transaction.
     *
     * @param tenantId tenant containing the record
     * @param domainClass domain class of the record
     * @param id identifier of the record to delete
     */
    void deleteRecord(String tenantId, Class domainClass, Serializable id) {
        tenantService.withTenant(tenantId) {
            domainClass.withTransaction {
                domainClass.get(id).delete(flush: true)
            }
        }
    }

    /**
     * Executes SQL using the data source registered under the given connection source name.
     *
     * @param connectionSourceName configured data source name
     * @param sql SQL statement to execute
     */
    void executeSql(String connectionSourceName, String sql) {
        SqlUtils.execute(connectionSourceService.getDataSource(connectionSourceName), sql)
    }
}
