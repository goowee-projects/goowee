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

import goowee.application.GooweeApplication
import goowee.application.TConnectionSource
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.WithoutTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.grails.datastore.mapping.core.connections.ConnectionSource
import org.grails.orm.hibernate.HibernateDatastore
import org.grails.orm.hibernate.connections.HibernateConnectionSourceSettings
import org.hibernate.SessionFactory
import org.springframework.transaction.annotation.Propagation

import javax.sql.DataSource
import java.sql.DriverManager

/**
 * Manages configured database connection sources and their Hibernate datastore connections.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@Transactional
@WithoutTenant
@CompileStatic
class ConnectionSourceService {

    HibernateDatastore hibernateDatastore
    GooweeApplication gooweeApplication

    /**
     * Installs the datastore's configured connections on first startup, or connects
     * previously installed non-embedded sources on subsequent startups.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void installOrConnect() {
        gooweeApplication.registerPrettyPrinter(TConnectionSource, '${it.tenant ? "TENANT " : "DATASOURCE "}"${it.name}" (${it.driverClassName})')

        if (!connectionSourceAlreadyInstalled()) {
            for (connectionSource in listDatastoreConnectionSource()) {
                connectionSource.embedded = true
                connectionSource.tenant = false
                new TConnectionSource(connectionSource).save(flush: true, failOnError: true)
                log.info "Installed datasource connection '${connectionSource.name}: ${connectionSource.url}'"
            }

        } else {
            for (connectionSource in list(filters: [embedded: false])) {
                log.info "Initializing datasource connection '${connectionSource.name}: ${connectionSource.url}'"
                connect(connectionSource)
            }
        }
    }

    /**
     * Checks whether connection source records have already been installed.
     *
     * @return {@code true} if at least one connection source record exists
     */
    private Boolean connectionSourceAlreadyInstalled() {
        return TConnectionSource.count()
    }

    /**
     * Returns the data source registered under the given connection source name.
     *
     * @param connectionSourceName name of the connection source
     * @return the corresponding data source
     */
    DataSource getDataSource(String connectionSourceName) {
        return hibernateDatastore.getDatastoreForConnection(connectionSourceName).dataSource
    }

    /**
     * Lists the names of all persisted connection sources.
     *
     * @return connection source names
     */
    List listAvailableDataSources() {
        return list().collect { it.name }
    }

    /**
     * Lists the class names of JDBC drivers currently available to the JVM.
     *
     * @return sorted JDBC driver class names
     */
    List<String> listAvailableDrivers() {
        List<String> results = []
        for (driver in DriverManager.drivers) {
            results.add(driver.getClass().getName())
        }
        return results.sort()
    }

    /**
     * Returns the schema generation modes supported by this application.
     *
     * @return supported schema generation modes
     */
    List<String> listAvailableSchemaGenerators() {
        return [
            'none',
            'create-only',
            'drop',
            'create',
            'create-drop',
            'validate',
            'update',
        ]
    }

    /**
     * Copies the connection settings from a datastore connection into a map.
     *
     * @param connectionSource datastore connection to describe
     * @return connection name, driver, dialect, schema mode, access mode, credentials, and URL
     */
    private Map buildConnectionSourceObject(ConnectionSource<SessionFactory, HibernateConnectionSourceSettings> connectionSource) {
        return [
            name           : connectionSource.name,
            driverClassName: connectionSource.settings.dataSource.driverClassName,
            dialect        : connectionSource.settings.dataSource.dialect?.name,
            dbCreate       : connectionSource.settings.dataSource.dbCreate,
            readOnly       : connectionSource.settings.dataSource.readOnly,
            username       : connectionSource.settings.dataSource.username,
            password       : connectionSource.settings.dataSource.password,
            url            : connectionSource.settings.dataSource.url,
        ]
    }

    /**
     * Collects the settings of every connection source registered in the Hibernate datastore.
     *
     * @return maps describing the registered connection sources
     */
    private List<Map> listDatastoreConnectionSource() {
        List<Map> results = []
        for (connectionSource in hibernateDatastore.connectionSources) {
            Map record = buildConnectionSourceObject(connectionSource)
            results.add(record)
        }
        return results
    }

    /**
     * Registers a persisted connection source with the Hibernate datastore.
     *
     * @param connectionSource connection source whose settings should be registered
     */
    void connect(TConnectionSource connectionSource) {
        hibernateDatastore.connectionSources.addConnectionSource(
            connectionSource.name as String, [
            'driverClassName'       : connectionSource.driverClassName,
            'dialect'               : connectionSource.dialect,
            'hibernate.hbm2ddl.auto': connectionSource.dbCreate,
            'readOnly'              : connectionSource.readOnly,
            'url'                   : connectionSource.url,
            'username'              : connectionSource.username,
            'password'              : connectionSource.password,
        ] as Map)
    }

    /**
     * Builds a connection source query using the supported filter fields: {@code id},
     * {@code name}, {@code tenantId}, {@code tenant}, and {@code embedded}.
     *
     * @param filters filter values to apply
     * @return the matching connection source criteria
     */
    @CompileDynamic
    private DetachedCriteria<TConnectionSource> buildQuery(Map filters) {
        def query = TConnectionSource.where {}

        if (filters.containsKey('id')) query = query.where { id == filters.id }
        if (filters.containsKey('name')) query = query.where { name == filters.name }
        if (filters.containsKey('tenantId')) query = query.where { tenant == true && name == filters.tenantId }
        if (filters.containsKey('tenant')) query = query.where { tenant == filters.tenant }
        if (filters.containsKey('embedded')) query = query.where { embedded == filters.embedded }

        return query
    }

    /**
     * Finds a connection source by its persistent identifier.
     *
     * @param id connection source identifier
     * @return the matching connection source, or {@code null} if none exists
     */
    TConnectionSource get(Serializable id) {
        return buildQuery(id: id).get()
    }

    /**
     * Finds the connection source associated with a tenant identifier.
     *
     * @param tenantId tenant identifier
     * @return the matching tenant connection source, or {@code null} if none exists
     */
    TConnectionSource getByTenantId(String tenantId) {
        return buildQuery(tenantId: tenantId).get()
    }

    /**
     * Finds the default connection source.
     *
     * @return the default connection source, or {@code null} if none exists
     */
    TConnectionSource getDefault() {
        return buildQuery(name: ConnectionSource.DEFAULT).get()
    }

    /**
     * Lists connection sources matching the supplied filters.
     * By default, results are sorted by tenant, embedded status, and name.
     *
     * @param filterParams filters accepted by {@link #buildQuery(Map)}
     * @param fetchParams datastore list options, including optional sorting and pagination
     * @return matching connection sources
     */
    List<TConnectionSource> list(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = [tenant: 'desc', embedded: 'desc', name: 'asc']
        def query = buildQuery(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Counts connection sources matching the supplied filters.
     *
     * @param filters filters accepted by {@link #buildQuery(Map)}
     * @return number of matching connection sources
     */
    Number count(Map filters = [:]) {
        def query = buildQuery(filters)
        return query.count()
    }

    /**
     * Creates and persists a connection source, registering it with the datastore if it validates.
     * Missing options default to a non-tenant, non-embedded, writable connection with schema mode
     * {@code none}; validation failures are controlled by {@code failOnError}.
     *
     * @param args connection source properties and optional {@code failOnError} flag
     * @return the created connection source, including validation errors if any
     */
    TConnectionSource create(Map args) {
        if (args.tenant == null) args.tenant = false
        if (args.embedded == null) args.embedded = false
        if (args.readOnly == null) args.readOnly = false
        if (args.dbCreate == null) args.dbCreate = 'none'
        if (args.failOnError == null) args.failOnError = false

        TConnectionSource obj = new TConnectionSource(args)

        obj.validate()
        if (!obj.hasErrors()) {
            connect(obj)
        }

        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Updates and persists a connection source, registering its updated settings if it validates.
     *
     * @param args updated connection source properties, including the required {@code id};
     *             {@code failOnError} defaults to {@code false}
     * @return the updated connection source, including validation errors if any
     */
    @CompileDynamic
    @Requires({ args.id })
    TConnectionSource update(Map args) {
        if (args.failOnError == null) args.failOnError = false

        TConnectionSource obj = get(args.id)
        obj.properties = args

        obj.validate()
        if (!obj.hasErrors()) {
            connect(obj)
        }

        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    /**
     * Deletes the connection source with the given identifier if it exists.
     *
     * @param id identifier of the connection source to delete
     */
    void delete(Serializable id) {
        TConnectionSource obj = get(id)
        if (obj) {
            obj.delete(flush: true)
        }
    }
}
