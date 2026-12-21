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
package goowee.commons.utils

import groovy.sql.GroovyRowResult
import groovy.sql.Sql
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j

import javax.sql.DataSource
import java.util.regex.Pattern

/**
 * Utility class for performing CRUD (Create, Read, Update, Delete) operations
 * on a relational database using a {@link DataSource}.
 * <p>
 * Values are passed to Groovy SQL as prepared-statement parameters. Table and
 * column names cannot be bound as parameters, so they are restricted to plain
 * SQL identifiers. These identifiers should still come from trusted application
 * code.
 * Custom SQL methods that accept a parameter list require a {@code ?} placeholder
 * in the query for each value. Use the overload without parameters only for
 * trusted, static SQL text.
 * </p>
 *
 * <h3>Example usage:</h3>
 * <pre>
 * DataSource ds = ...
 * GroovyRowResult row = SqlUtils.get(ds, "person", [id: 1])
 * List&lt;GroovyRowResult&gt; people = SqlUtils.list(ds, "person", [name: "John"])
 * </pre>
 *
 * Author: Gianluca Sartori
 */
@Slf4j
@CompileStatic
class SqlUtils {

    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile('[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*')

    /**
     * Retrieves the first row matching the supplied key values.
     *
     * <p>Each map key is treated as a column identifier. Values are bound as
     * prepared-statement parameters; a {@code null} value matches SQL
     * {@code NULL}.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param table the table name, optionally schema-qualified
     * @param keys column names and values used to filter the row
     * @return the first matching row, or {@code null} if no row matches
     * @throws IllegalArgumentException if the table or a column name is not a valid SQL identifier
     */
    static GroovyRowResult get(DataSource dataSource, String table, Map keys) {
        Sql sql = new Sql(dataSource)
        try {
            Query query = generateSelect(false, table, [], keys)
            log.trace(query.text)
            List<GroovyRowResult> results = sql.rows(query.text, query.params)
            return results ? results[0] : null
        } finally {
            sql.close()
        }
    }

    /**
     * Retrieves rows matching optional filters, with optional sorting and pagination.
     *
     * <p>Filter values are bound as prepared-statement parameters. A collection
     * value matches any of its members, with {@code null} members matching SQL
     * {@code NULL}; an empty collection matches no rows. {@code fetchParams}
     * supports integer {@code offset} and {@code max} values, plus a {@code sort}
     * map of column names to {@code ASC} or {@code DESC} directions.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param table the table name, optionally schema-qualified
     * @param filterParams optional column names and values used to filter rows
     * @param fetchParams optional sorting and pagination options
     * @return matching rows, or an empty list if no rows match
     * @throws IllegalArgumentException if a table, column, or sort direction is invalid
     */
    static List<GroovyRowResult> list(DataSource dataSource, String table, Map filterParams = [:], Map fetchParams = [:]) {
        return list(dataSource, table, [], filterParams, fetchParams)
    }

    /**
     * Retrieves rows matching optional filters, with selected filters using a
     * substring {@code LIKE} match and optional sorting and pagination.
     *
     * <p>Every name in {@code fieldsInLike} that also appears in
     * {@code filterParams} uses {@code LIKE '%value%'}. All filter values are
     * bound as prepared-statement parameters. {@code fetchParams} may contain
     * {@code offset} and {@code max} integer values, and {@code sort}, a map of
     * column names to {@code ASC} or {@code DESC} directions.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param table the table name, optionally schema-qualified
     * @param fieldsInLike column names whose filters should use substring matching
     * @param filterParams optional column names and values used to filter rows
     * @param fetchParams optional sorting and pagination options
     * @return matching rows, or an empty list if no rows match
     * @throws IllegalArgumentException if a table, column, or sort direction is invalid
     */
    static List<GroovyRowResult> list(DataSource dataSource, String table, List fieldsInLike, Map filterParams = [:], Map fetchParams = [:]) {
        Sql sql = new Sql(dataSource)
        try {
            Query query = generateSelect(false, table, fieldsInLike, filterParams, fetchParams)
            log.trace(query.text)
            Integer offset = fetchParams.offset as Integer ?: 0
            Integer maxRows = fetchParams.max as Integer ?: 0
            return sql.rows(query.text, query.params, offset, maxRows)
        } finally {
            sql.close()
        }
    }

    /**
     * Counts rows matching the supplied filters.
     *
     * <p>Filter values are bound as prepared-statement parameters. A collection
     * value matches any of its members, with {@code null} members matching SQL
     * {@code NULL}; an empty collection matches no rows.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param table the table name, optionally schema-qualified
     * @param filterParams optional column names and values used to filter rows
     * @return the number of matching rows
     * @throws IllegalArgumentException if the table or a column name is not a valid SQL identifier
     */
    static Integer count(DataSource dataSource, String table, Map filterParams = [:]) {
        Sql sql = new Sql(dataSource)
        try {
            Query query = generateSelect(true, table, [], filterParams)
            log.trace(query.text)
            List<GroovyRowResult> results = sql.rows(query.text, query.params)
            return results[0][0] as Integer
        } finally {
            sql.close()
        }
    }

    /**
     * Inserts a row using the supplied column names and values.
     *
     * <p>Column names are validated SQL identifiers; values, including
     * {@code null}, are bound as prepared-statement parameters.</p>
     *
     * @param dataSource the data source used to execute the insert
     * @param table the table name, optionally schema-qualified
     * @param values column names and values to insert; must contain at least one entry
     * @return generated key rows returned by Groovy SQL; the list may be empty when the database returns no keys
     * @throws IllegalArgumentException if the table or a column name is invalid, or {@code values} is empty
     */
    static List<List<Object>> create(DataSource dataSource, String table, Map values) {
        Sql sql = new Sql(dataSource)
        try {
            Query query = generateInsert(table, values)
            log.trace(query.text)
            return sql.executeInsert(query.text, query.params)
        } finally {
            sql.close()
        }
    }

    /**
     * Updates rows matching the supplied key values.
     *
     * <p>Update values and key values are bound as prepared-statement parameters.
     * A {@code null} key matches SQL {@code NULL}. If {@code keys} is empty, all
     * rows in the table are updated.</p>
     *
     * @param dataSource the data source used to execute the update
     * @param table the table name, optionally schema-qualified
     * @param keys column names and values used to select rows to update
     * @param values column names and replacement values; must contain at least one entry
     * @return the number of rows updated
     * @throws IllegalArgumentException if a table or column name is invalid, or {@code values} is empty
     */
    static Integer update(DataSource dataSource, String table, Map keys, Map values) {
        Sql sql = new Sql(dataSource)
        try {
            Query query = generateUpdate(table, keys, values)
            log.trace(query.text)
            return sql.executeUpdate(query.text, query.params)
        } finally {
            sql.close()
        }
    }

    /**
     * Deletes rows matching the supplied key values.
     *
     * <p>Key values are bound as prepared-statement parameters. A {@code null}
     * key matches SQL {@code NULL}. If {@code keys} is empty, all rows in the
     * table are deleted.</p>
     *
     * @param dataSource the data source used to execute the delete
     * @param table the table name, optionally schema-qualified
     * @param keys column names and values used to select rows to delete
     * @return the number of rows deleted
     * @throws IllegalArgumentException if the table or a column name is not a valid SQL identifier
     */
    static Integer delete(DataSource dataSource, String table, Map keys) {
        Sql sql = new Sql(dataSource)
        try {
            Query query = generateDelete(table, keys)
            log.trace(query.text)
            return sql.executeUpdate(query.text, query.params)
        } finally {
            sql.close()
        }
    }

    /**
     * Executes trusted, static SELECT SQL without bound values, with optional
     * pagination.
     *
     * <p>For query text containing values from outside the application, use
     * {@link #select(DataSource, String, List, Map)} and provide a {@code ?}
     * placeholder for each value.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param query trusted SQL SELECT text
     * @param fetchParams optional {@code offset} and {@code max} integer values
     * @return the selected rows, or an empty list if no rows match
     */
    static List<GroovyRowResult> select(DataSource dataSource, String query, Map fetchParams = [:]) {
        return select(dataSource, query, [], fetchParams)
    }

    /**
     * Executes a SELECT query with bound values and optional pagination.
     *
     * <p>The query must contain a {@code ?} placeholder for each item in
     * {@code params}. Values are bound by Groovy SQL and are not interpreted as
     * SQL syntax.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param query SQL SELECT text containing parameter placeholders
     * @param params values bound to the query placeholders, in order
     * @param fetchParams optional {@code offset} and {@code max} integer values
     * @return the selected rows, or an empty list if no rows match
     */
    static List<GroovyRowResult> select(DataSource dataSource, String query, List params, Map fetchParams = [:]) {
        Sql sql = new Sql(dataSource)
        try {
            log.trace(query)
            Integer offset = fetchParams.offset as Integer ?: 0
            Integer maxRows = fetchParams.max as Integer ?: 0
            return sql.rows(query, params, offset, maxRows)
        } finally {
            sql.close()
        }
    }

    /**
     * Executes trusted, static SQL without bound values.
     *
     * <p>For query text containing values from outside the application, use
     * {@link #execute(DataSource, String, List)} and provide a {@code ?}
     * placeholder for each value.</p>
     *
     * @param dataSource the data source used to execute the statement
     * @param query trusted SQL statement text
     * @return {@code true} if the statement produced a result set; {@code false} otherwise
     */
    static Boolean execute(DataSource dataSource, String query) {
        return execute(dataSource, query, [])
    }

    /**
     * Executes a SQL statement with bound values.
     *
     * <p>The query must contain a {@code ?} placeholder for each item in
     * {@code params}. Values are bound by Groovy SQL and are not interpreted as
     * SQL syntax.</p>
     *
     * @param dataSource the data source used to execute the statement
     * @param query SQL statement text containing parameter placeholders
     * @param params values bound to the query placeholders, in order
     * @return {@code true} if the statement produced a result set; {@code false} otherwise
     */
    static Boolean execute(DataSource dataSource, String query, List params) {
        Sql sql = new Sql(dataSource)
        try {
            log.trace(query)
            return sql.execute(query, params)
        } finally {
            sql.close()
        }
    }

    /**
     * Executes trusted, static SELECT SQL without bound values.
     *
     * <p>For query text containing values from outside the application, use
     * {@link #executeSelect(DataSource, String, List)} and provide a {@code ?}
     * placeholder for each value.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param query trusted SQL SELECT text
     * @return the selected rows, or an empty list if no rows match
     */
    static List<GroovyRowResult> executeSelect(DataSource dataSource, String query) {
        return executeSelect(dataSource, query, [])
    }

    /**
     * Executes a SELECT query with bound values and returns the resulting rows.
     *
     * <p>The query must contain a {@code ?} placeholder for each item in
     * {@code params}. Values are bound by Groovy SQL and are not interpreted as
     * SQL syntax.</p>
     *
     * @param dataSource the data source used to execute the query
     * @param query SQL SELECT text containing parameter placeholders
     * @param params values bound to the query placeholders, in order
     * @return the selected rows, or an empty list if no rows match
     */
    static List<GroovyRowResult> executeSelect(DataSource dataSource, String query, List params) {
        Sql sql = new Sql(dataSource)
        try {
            log.trace(query)
            return sql.rows(query, params)
        } finally {
            sql.close()
        }
    }

    private static Query generateWhere(Map filterParams, List fieldsInLike = []) {
        String query = ''
        List<Object> params = []
        if (filterParams) {
            List<String> conditions = []
            for (Object rawEntry : filterParams.entrySet()) {
                Map.Entry entry = (Map.Entry) rawEntry
                String field = validateIdentifier(entry.key as String)
                Object value = entry.value

                if (value == null) {
                    conditions.add("$field IS NULL".toString())
                } else if (fieldsInLike.contains(entry.key)) {
                    conditions.add("$field LIKE ?".toString())
                    params.add("%${value}%".toString())
                } else if (value instanceof Collection) {
                    Collection items = (Collection) value
                    if (items.isEmpty()) {
                        conditions.add('1 = 0')
                    } else {
                        List<String> alternatives = []
                        for (Object item : items) {
                            if (item == null) {
                                alternatives.add("$field IS NULL".toString())
                            } else {
                                alternatives.add("$field = ?".toString())
                                params.add(item)
                            }
                        }
                        conditions.add("(${alternatives.join(' OR ')})".toString())
                    }
                } else {
                    conditions.add("$field = ?".toString())
                    params.add(value)
                }
            }
            query = " WHERE ${conditions.join(' AND ')}"
        }
        return new Query(query, params)
    }

    private static Query generateSelect(Boolean count, String table, List fieldsInLike = [], Map filterParams = [:], Map fetchParams = [:]) {
        StringBuilder query = new StringBuilder(count ? 'SELECT COUNT(*) FROM ' : 'SELECT * FROM ')
        query.append(validateIdentifier(table))
        Query where = generateWhere(filterParams, fieldsInLike)
        query.append(where.text)

        if (fetchParams.sort) {
            Map sort = (Map) fetchParams.sort
            List<String> orderBy = []
            for (Object rawEntry : sort.entrySet()) {
                Map.Entry entry = (Map.Entry) rawEntry
                String field = validateIdentifier(entry.key as String)
                String direction = (entry.value as String)?.toUpperCase(Locale.ROOT)
                if (direction != 'ASC' && direction != 'DESC') {
                    throw new IllegalArgumentException("Invalid sort direction: ${entry.value}")
                }
                orderBy.add("$field $direction".toString())
            }
            if (orderBy) {
                query.append(' ORDER BY ').append(orderBy.join(', '))
            }
        }
        return new Query(query.toString(), where.params)
    }

    private static Query generateInsert(String table, Map values) {
        if (!values) {
            throw new IllegalArgumentException('At least one value is required for insert')
        }
        List<String> fields = []
        List<String> placeholders = []
        List<Object> params = []
        for (Object rawEntry : values.entrySet()) {
            Map.Entry entry = (Map.Entry) rawEntry
            fields.add(validateIdentifier(entry.key as String))
            placeholders.add('?')
            params.add(entry.value)
        }
        String query = "INSERT INTO ${validateIdentifier(table)} (${fields.join(', ')}) VALUES (${placeholders.join(', ')})"
        return new Query(query, params)
    }

    private static Query generateUpdate(String table, Map keys, Map values) {
        if (!values) {
            throw new IllegalArgumentException('At least one value is required for update')
        }
        List<String> assignments = []
        List<Object> params = []
        for (Object rawEntry : values.entrySet()) {
            Map.Entry entry = (Map.Entry) rawEntry
            assignments.add("${validateIdentifier(entry.key as String)} = ?".toString())
            params.add(entry.value)
        }

        Query where = generateWhere(keys)
        params.addAll(where.params)
        return new Query("UPDATE ${validateIdentifier(table)} SET ${assignments.join(', ')}${where.text}", params)
    }

    private static Query generateDelete(String table, Map keys) {
        Query where = generateWhere(keys)
        return new Query("DELETE FROM ${validateIdentifier(table)}${where.text}", where.params)
    }

    private static String validateIdentifier(String identifier) {
        if (!identifier || !IDENTIFIER_PATTERN.matcher(identifier).matches()) {
            throw new IllegalArgumentException("Invalid SQL identifier: ${identifier}")
        }
        return identifier
    }

    private static class Query {
        final String text
        final List<Object> params

        Query(String text, List<Object> params) {
            this.text = text
            this.params = params
        }
    }
}
