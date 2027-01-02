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

import goowee.commons.utils.DateUtils
import goowee.elements.WebRequestAware
import goowee.elements.core.Elements
import goowee.security.CryptoService
import goowee.security.SecurityService
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.transactions.Transactional
import groovy.json.JsonBuilder
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import jakarta.servlet.http.HttpServletRequest

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Creates, queries, and verifies tenant audit log entries with keyed integrity digests.
 *
 * @author Gianluca Sartori
 */

@CurrentTenant
@CompileStatic
class AuditService implements WebRequestAware {

    SecurityService securityService
    CryptoService cryptoService

    /**
     * Records an audit entry for a domain object using its properties as the message.
     *
     * @param operation operation being audited
     * @param domainObject object whose state is recorded
     */
    void log(AuditOperation operation, Object domainObject) {
        Map properties = Elements.toMap(domainObject)
        String message = prettyProperties(properties)
        log(operation, message, domainObject.toString(), null, null)
    }

    /**
     * Records an audit entry for a domain class with before and optional after state maps.
     *
     * @param operation operation being audited
     * @param domainObject domain class whose state is recorded
     * @param stateBefore state before the operation
     * @param stateAfter state after the operation, if available
     */
    void log(AuditOperation operation, Class domainObject, Map stateBefore, Map stateAfter = null) {
        String prettyStateBefore = prettyProperties(stateBefore)
        String prettyStateAfter = prettyProperties(stateAfter)
        log(operation, domainObject.toString(), prettyStateBefore, prettyStateAfter)
    }

    /**
     * Records an audit entry for a domain class with string representations of before and after state.
     *
     * @param operation operation being audited
     * @param domainObject domain class whose state is recorded
     * @param stateBefore state before the operation
     * @param stateAfter state after the operation, if available
     */
    void log(AuditOperation operation, Class domainObject, String stateBefore, String stateAfter = null) {
        log(operation, domainObject.toString(), stateBefore, stateAfter)
    }

    /**
     * Records an audit entry for a named object with before and optional after state.
     *
     * @param operation operation being audited
     * @param objectName name or type of the object being audited
     * @param stateBefore state before the operation
     * @param stateAfter state after the operation, if available
     */
    void log(AuditOperation operation, String objectName, String stateBefore, String stateAfter = null) {
        log(operation, null, objectName, stateBefore, stateAfter)
    }

    /**
     * Records an audit entry containing a message without object state.
     *
     * @param operation operation being audited
     * @param message audit message
     */
    void log(AuditOperation operation, String message) {
        log(operation, message, null, null, null)
    }

    /**
     * Persists an audit entry with optional request metadata and an HMAC integrity digest.
     *
     * @param operation operation being audited
     * @param message audit message
     * @param objectName name or type of the audited object
     * @param stateBefore serialized state before the operation
     * @param stateAfter serialized state after the operation
     */
    @Transactional
    void log(AuditOperation operation, String message, String objectName, String stateBefore, String stateAfter) {
        String username = securityService.currentUsername ?: SecurityService.USERNAME_SUPERADMIN
        LocalDateTime dateCreated = LocalDateTime.now()

        Map log = buildLog(dateCreated, username, operation, message, objectName, stateBefore, stateAfter, getClientIp(), getClientUserAgent())
        Map integrity = buildLogIntegrity(log)

        // We can not use the following to compute HMAC since they could be different on each request
        log.port = getClientPort()
        log.requestInfo = getClientRequestInfo()

        TAuditLog obj = new TAuditLog(log + integrity)
        obj.dateCreated = dateCreated
        obj.save(flush: true, failOnError: true)
    }

    /**
     * Verifies an audit entry's digest using the current tenant's AES key.
     *
     * @param obj audit entry to verify
     * @return {@code true} if its digest matches the recorded fields
     */
    Boolean verifyLogIntegrity(TAuditLog obj) {
        if (obj.digest == null) return false

        Map log = buildLog(obj.dateCreated, obj.username, obj.operation, obj.message, obj.objectName, obj.stateBefore, obj.stateAfter, obj.ip, obj.userAgent)
        byte[] AESKey = cryptoService.getTenantAESKey()
        String actualDigest = computeHmac(log, AESKey)

        return MessageDigest.isEqual(actualDigest.bytes, obj.digest.bytes)
    }

    /**
     * Lists audit entries whose integrity digest is missing or invalid.
     *
     * @return audit entries that fail integrity verification
     */
    List<TAuditLog> listInvalidLogIntegrity() {
        List<TAuditLog> invalidLogs = []
        for (TAuditLog obj in list()) {
            if (!verifyLogIntegrity(obj)) {
                invalidLogs.add(obj)
            }
        }
        return invalidLogs
    }

    /**
     * Builds the canonical audit log fields used for persistence and integrity verification.
     *
     * @param dateCreated audit timestamp
     * @param username username associated with the operation
     * @param operation operation type
     * @param message audit message
     * @param objectName name or type of the audited object
     * @param stateBefore state before the operation
     * @param stateAfter state after the operation
     * @param ip client IP address
     * @param userAgent client user agent
     * @return canonical audit fields, including a seed
     */
    private Map buildLog(LocalDateTime dateCreated, String username, AuditOperation operation, String message, String objectName, String stateBefore, String stateAfter, String ip, String userAgent) {
        String sDateCreated = DateUtils.format(dateCreated, 'yyyy-MM-dd @ HH:mm:ss')
        String sOperation = operation.toString()

        Map log = [
            ip         : ip,
            userAgent  : userAgent,
            operation  : sOperation,
            message    : message?.take(TAuditLog.LOG_MESSAGE_MAX_SIZE),
            objectName : objectName,
            stateBefore: stateBefore?.take(TAuditLog.LOG_MESSAGE_MAX_SIZE),
            stateAfter : stateAfter?.take(TAuditLog.LOG_MESSAGE_MAX_SIZE),
            username   : username,
            dateCreated: sDateCreated,
            seed       : generateLogSeed(username, sOperation, sDateCreated),
        ]

        return log
    }

    /**
     * Creates the integrity digest field for the canonical audit data.
     *
     * @param log canonical audit fields
     * @return map containing the HMAC digest
     */
    private Map buildLogIntegrity(Map log) {
        byte[] AESKey = cryptoService.getTenantAESKey()

        Map integrity = [
            digest: computeHmac(log, AESKey),
        ]

        return integrity
    }

    /**
     * Generates a short seed from the username, operation, and formatted timestamp.
     *
     * @param username username associated with the operation
     * @param operation operation name
     * @param dateCreated formatted creation timestamp
     * @return generated seed
     */
    private String generateLogSeed(String username, String operation, String dateCreated) {
        return username.take(1) + operation.take(2) + dateCreated.take(3)
    }

    /**
     * Returns the remote address from the current request, if available.
     *
     * @return remote address, or {@code null} when no request is available
     */
    private String getClientIp() {
        HttpServletRequest currentRequest = getCurrentRequest()
        if (currentRequest == null) {
            return null
        }

        return currentRequest.getRemoteAddr()
    }

    /**
     * Returns the current request, or {@code null} when no request is available.
     *
     * @return current HTTP request, or {@code null}
     */
    private HttpServletRequest getCurrentRequest() {
        if (!hasRequest()) {
            return null
        }

        return request
    }

    /**
     * Returns the user agent from the current request.
     *
     * @return user agent, or {@code null} when no request is available
     */
    private String getClientUserAgent() {
        HttpServletRequest currentRequest = getCurrentRequest()
        if (currentRequest == null) {
            return null
        }

        return currentRequest.getHeader('User-Agent')
    }

    /**
     * Returns the remote port from the current request, if available.
     *
     * @return remote port, or {@code null} when no request is available
     */
    private String getClientPort() {
        HttpServletRequest currentRequest = getCurrentRequest()
        if (currentRequest == null) {
            return null
        }

        return currentRequest.getRemotePort()
    }

    /**
     * Collects selected proxy and forwarding headers into a readable request information string.
     *
     * @return selected headers joined into a string, or {@code null} when no request is available
     */
    private String getClientRequestInfo() {
        HttpServletRequest currentRequest = getCurrentRequest()
        if (currentRequest == null) {
            return null
        }

        List relevantHeaders = [
            'CF-Connecting-IP',        // Cloudflare: actual client IP behind its CDN
            'True-Client-IP',          // Akamai / other CDNs: actual client IP
            'X-Forwarded-For',         // De facto proxy standard: client and proxy IPs
            'X-Real-IP',               // Nginx: actual client IP
            'X-Cluster-Client-IP',     // Some load balancers / proxy clusters: client IP
            'Client-IP',               // Less common proxies: original client IP
            'X-Originating-IP',        // Some webmail services / proxies: original client IP
            'X-Remote-IP',             // Some private proxies: original client IP
            'X-Client-IP',             // Custom proxy: actual client IP
            'Proxy-Client-IP',         // Legacy proxy / servlet container: client IP
            'WL-Proxy-Client-IP',      // WebLogic: client IP behind the proxy
            'X-Forwarded',             // Generic variant of X-Forwarded-For
            'X-Forwarded-Host',        // Does not contain an IP, but can help reconstruct the connection
            'Via'                      // RFC 7230: list of proxies traversed; informational
        ]

        Map results = [:]
        for (header in relevantHeaders) {
            String ip = currentRequest.getHeader(header)
            if (ip != null && ip.length() != 0 && !'unknown'.equalsIgnoreCase(ip)) {
                results.put(header, ip)
            }
        }

        return results.collect { k, v -> "${k} = ${v}" }.join(', ')
    }

    /**
     * Converts property values to strings and formats them as pretty-printed JSON.
     *
     * @param properties property map to format
     * @return pretty-printed JSON representation
     */
    private String prettyProperties(Map properties) {
        Map stringifiedProperties = properties.collectEntries { [(it.key): it.value.toString()] } as Map
        String json = new JsonBuilder(stringifiedProperties).toPrettyString()
        return json
    }

    /**
     * Computes a deterministic HMAC-SHA256 digest of a map using sorted keys.
     *
     * @param log fields to include in the digest
     * @param secret key used to compute the HMAC
     * @return lowercase hexadecimal digest
     */
    private String computeHmac(Map log, byte[] secret) {
        // Sort keys to ensure deterministic order
        def sortedKeys = log.keySet().sort()

        // Build canonical string representation
        String canonical = sortedKeys.collect { k ->
            "${k}=${log[k]}"
        }.join('|')

        // Create HMAC-SHA256
        Mac mac = Mac.getInstance("HmacSHA256")
        SecretKeySpec keySpec = new SecretKeySpec(secret, "HmacSHA256")
        mac.init(keySpec)

        byte[] hmacBytes = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8))

        // Return as lowercase hex string
        return hmacBytes.encodeHex().toString()
    }

    /**
     * Builds an audit query filtered by ID, date range, operation, username, or search text.
     * Asterisks in the search text are treated as SQL-style wildcards.
     *
     * @param filterParams audit filter values
     * @return matching audit log criteria
     */
    @CompileDynamic
    private DetachedCriteria<TAuditLog> buildQuery(Map filterParams) {
        def query = TAuditLog.where {}

        if (filterParams.containsKey('id')) query = query.where { id == filterParams.id }
        if (filterParams.dateFrom) query = query.where { dateCreated >= LocalDateTime.of(filterParams.dateFrom, LocalTime.MIN) }
        if (filterParams.dateTo) query = query.where { dateCreated <= LocalDateTime.of(filterParams.dateTo, LocalTime.MAX) }
        if (filterParams.operation) query = query.where { operation == filterParams.operation }
        if (filterParams.username) query = query.where { username == filterParams.username }
        if (filterParams.find) {
            String search = filterParams.find.replaceAll('\\*', '%')
            query = query.where {
                true
                    || ip =~ "%${search}%"
                    || userAgent =~ "%${search}%"
                    || username =~ "%${search}%"
                    || message =~ "%${search}%"
                    || objectName =~ "%${search}%"
                    || stateBefore =~ "%${search}%"
                    || stateAfter =~ "%${search}%"
            }
        }

        return query
    }

    /**
     * Finds an audit entry by its persistent identifier.
     *
     * @param id audit entry identifier
     * @return matching audit entry, or {@code null} if none exists
     */
    TAuditLog get(Serializable id) {
        return buildQuery(id: id).get()
    }

    /**
     * Lists audit entries matching the supplied filters, newest first by default.
     *
     * @param filterParams audit filters
     * @param fetchParams GORM list options, including optional sorting and pagination
     * @return matching audit entries
     */
    List<TAuditLog> list(Map filterParams = [:], Map fetchParams = [:]) {
        if (!fetchParams.sort) fetchParams.sort = [dateCreated: 'desc']
        def query = buildQuery(filterParams)
        return query.list(fetchParams)
    }

    /**
     * Counts audit entries matching the supplied filters.
     *
     * @param filterParams audit filters
     * @return number of matching audit entries
     */
    Number count(Map filterParams = [:]) {
        def query = buildQuery(filterParams)
        return query.count()
    }
}
