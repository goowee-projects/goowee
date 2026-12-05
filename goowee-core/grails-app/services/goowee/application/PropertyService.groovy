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
package goowee.application

import goowee.commons.utils.FileUtils
import groovy.transform.CompileStatic

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Defines typed property accessors and value validation shared by application and tenant properties.
 *
 * @author Gianluca Sartori
 */

@CompileStatic
abstract class PropertyService {

    protected static final Map<String, Map<String, Object>> inMemoryProperties = [:]
    protected static final Map<String, Closure> onChangeRegistry = [:]

    /**
     * Persists a typed property value in the concrete property store.
     *
     * @param type property value type
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     * @param validation optional validation result
     */
    abstract void setValue(PropertyType type, String name, Object value, Object defaultValue = null, String validation = null)

    /**
     * Reads a typed property value from the concrete property store.
     *
     * @param type property value type
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return property value, or {@code null} if it does not exist
     */
    abstract Object getValue(PropertyType type, String name, Boolean reload = false)

    /**
     * Registers a callback to run when the named property changes.
     * The callback receives the old value, new value, and default value.
     *
     * @param name property name
     * @param closure callback to invoke when the property changes
     */
    void onChange(String name, Closure closure) {
        onChangeRegistry[name] = closure
    }

    /**
     * Returns a string property, using an empty string when the value is missing.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return property value or an empty string
     */
    String getString(String name, Boolean reload = false) {
        return getValue(PropertyType.STRING, name, reload) as String ?: ''
    }

    /**
     * Returns a normalized filename property, using an empty string when the value is missing.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return normalized filename or an empty string
     */
    String getFilename(String name, Boolean reload = false) {
        String value = getValue(PropertyType.FILENAME, name, reload) as String ?: ''
        return FileUtils.normalizePathname(value)
    }

    /**
     * Returns a normalized directory property, using an empty string when the value is missing.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return normalized directory path or an empty string
     */
    String getDirectory(String name, Boolean reload = false) {
        String value = getValue(PropertyType.DIRECTORY, name, reload) as String ?: ''
        return FileUtils.normalizePath(value)
    }

    /**
     * Returns a URL property, using an empty string when the value is missing.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return URL value or an empty string
     */
    String getUrl(String name, Boolean reload = false) {
        String value = getValue(PropertyType.URL, name, reload) as String ?: ''
        return value
    }

    /**
     * Returns a numeric property.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return numeric value, or {@code null} if missing
     */
    Number getNumber(String name, Boolean reload = false) {
        return getValue(PropertyType.NUMBER, name, reload) as Number
    }

    /**
     * Returns a boolean property.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return boolean value, or {@code null} if missing
     */
    Boolean getBoolean(String name, Boolean reload = false) {
        return getValue(PropertyType.BOOL, name, reload) as Boolean
    }

    /**
     * Returns a date property.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return date value, or {@code null} if missing
     */
    LocalDate getDate(String name, Boolean reload = false) {
        return getValue(PropertyType.DATE, name, reload) as LocalDate
    }

    /**
     * Returns a time property.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return time value, or {@code null} if missing
     */
    LocalTime getTime(String name, Boolean reload = false) {
        return getValue(PropertyType.TIME, name, reload) as LocalTime
    }

    /**
     * Returns a date-time property.
     *
     * @param name property name
     * @param reload whether to reload the value instead of using a cached value
     * @return date-time value, or {@code null} if missing
     */
    LocalDateTime getDateTime(String name, Boolean reload = false) {
        return getValue(PropertyType.DATETIME, name, reload) as LocalDateTime
    }

    /**
     * Stores a boolean property.
     *
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     */
    void setBoolean(String name, Boolean value, Boolean defaultValue = null) {
        setValue(PropertyType.BOOL, name, value, defaultValue)
    }

    /**
     * Stores a numeric property.
     *
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     */
    void setNumber(String name, Number value, Number defaultValue = null) {
        setValue(PropertyType.NUMBER, name, value, defaultValue)
    }

    /**
     * Stores a date-time property.
     *
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     */
    void setDateTime(String name, LocalDateTime value, LocalDateTime defaultValue = null) {
        setValue(PropertyType.DATETIME, name, value, defaultValue)
    }

    /**
     * Stores a date property.
     *
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     */
    void setDate(String name, LocalDate value, LocalDate defaultValue = null) {
        setValue(PropertyType.DATE, name, value, defaultValue)
    }

    /**
     * Stores a time property.
     *
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     */
    void setTime(String name, LocalTime value, LocalTime defaultValue = null) {
        setValue(PropertyType.TIME, name, value, defaultValue)
    }

    /**
     * Stores a string property.
     *
     * @param name property name
     * @param value value to store
     * @param defaultValue optional default value
     */
    void setString(String name, String value, String defaultValue = null) {
        setValue(PropertyType.STRING, name, value, defaultValue)
    }

    /**
     * Normalizes and stores a filename property, recording whether the path points to an existing file.
     *
     * @param name property name
     * @param value filename to store
     * @param defaultValue optional default filename
     */
    void setFilename(String name, String value, String defaultValue = null) {
        def processedValue = FileUtils.normalizePathname(value)
        def processedDefaultValue = FileUtils.normalizePathname(defaultValue)
        def validation = validateFilename(processedValue)
        setValue(PropertyType.FILENAME, name, processedValue, processedDefaultValue, validation)
    }

    /**
     * Checks whether a value names an existing file.
     *
     * @param value filename to validate
     * @return empty string when valid or empty; otherwise a validation message
     */
    String validateFilename(String value) {
        if (!value)
            return ''

        File f = new File(value)
        if (!f.exists() || !f.isFile()) {
            return "Does not exist or is not a file"
        }

        return ''
    }

    /**
     * Normalizes and stores a directory property, recording whether the path points to an existing directory.
     *
     * @param name property name
     * @param value directory path to store
     * @param defaultValue optional default directory path
     */
    void setDirectory(String name, String value, String defaultValue = null) {
        def processedValue = FileUtils.normalizePath(value)
        def processedDefaultValue = FileUtils.normalizePath(defaultValue)
        def validation = validateDirectory(processedValue)
        setValue(PropertyType.DIRECTORY, name, processedValue, processedDefaultValue, validation)
    }

    /**
     * Checks whether a value names an existing directory.
     *
     * @param value directory path to validate
     * @return empty string when valid or empty; otherwise a validation message
     */
    String validateDirectory(String value) {
        if (!value)
            return ''

        File f = new File(value)
        if (!f.exists() || !f.isDirectory()) {
            return "Does not exist or is not a directory"
        }

        return ''
    }

    /**
     * Stores a URL property and records whether the value can be parsed as a URL.
     *
     * @param name property name
     * @param value URL to store
     * @param defaultValue optional default URL
     */
    void setUrl(String name, String value, String defaultValue = null) {
        def processedValue = value // TBD
        def processedDefaultValue = defaultValue // TBD
        def validation = validateUrl(processedValue)
        setValue(PropertyType.URL, name, processedValue, processedDefaultValue, validation)
    }

    /**
     * Checks whether a value can be parsed as a URL.
     *
     * @param value URL to validate
     * @return empty string when valid or empty; otherwise the parsing error message
     */
    String validateUrl(String value) {
        if (!value)
            return ''

        try {
            URL url = new URL(value)
            return ''

        } catch (Exception e) {
            return e.message
        }
    }
}
