/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.security

import spock.lang.Specification

import java.lang.reflect.Method

class OidcAuthenticationControllerSpec extends Specification {

    void 'recognizes OIDC-prefixed provider tags'() {
        expect:
        AuthenticationProviderType.fromName(tag) == providerType
        providerType.isOidcProvider()

        where:
        tag             | providerType
        'OIDC_GOOGLE'   | AuthenticationProviderType.OIDC_GOOGLE
        'OIDC_MS_ENTRA' | AuthenticationProviderType.OIDC_MS_ENTRA
        'OIDC_SAP_IAS'  | AuthenticationProviderType.OIDC_SAP_IAS
        'OIDC_GENERIC'  | AuthenticationProviderType.OIDC_GENERIC
    }

    void 'does not recognize unprefixed OIDC provider tags'() {
        expect:
        ['GOOGLE', 'MS_ENTRA', 'SAP_IAS', 'OIDC'].every { !AuthenticationProviderType.fromName(it) }
    }

    void 'redacts tokens and user profile data in server response details'() {
        given:
        OidcAuthenticationController controller = new OidcAuthenticationController()
        Method formatResponse = OidcAuthenticationController.getDeclaredMethod('formatResponse', Map)
        formatResponse.accessible = true
        String body = '{"error":"invalid_grant","error_description":"Code expired",' +
            '"access_token":"access-secret","id_token":"id-secret","email":"alice@example.org"}'
        Map serverResponse = [
            status : 400,
            uri    : 'https://issuer.example.org/token',
            headers: [
                'content-type': ['application/json'],
                'set-cookie': ['session-secret'],
            ],
            body   : body,
        ]

        when:
        String details = formatResponse.invoke(controller, serverResponse) as String

        then:
        details.contains('"error": "invalid_grant"')
        details.contains('"error_description": "Code expired"')
        details.contains('[REDACTED]')
        !details.contains('access-secret')
        !details.contains('id-secret')
        !details.contains('alice@example.org')
        !details.contains('session-secret')
    }

    void 'formats response bodies as readable and escaped HTML'() {
        given:
        OidcAuthenticationController controller = new OidcAuthenticationController()
        Method responseDetailsHtml = OidcAuthenticationController.getDeclaredMethod('responseDetailsHtml', String, List)
        responseDetailsHtml.accessible = true
        String body = '{"error":"<script>alert(1)</script>","id_token":"id-secret",' +
            '"email":"alice@example.org"}'
        Map serverResponse = [
            status : 400,
            uri    : 'https://issuer.example.org/token',
            headers: ['content-type': ['application/json']],
            body   : body,
        ]

        when:
        String html = responseDetailsHtml.invoke(
            controller,
            (Object[]) ['OIDC sign-in failed', [serverResponse]],
        ) as String

        then:
        html.contains('<h6 class="mb-2">HTTP 400 from https://issuer.example.org/token</h6>')
        html.contains('Response headers')
        html.contains('content-type: application/json')
        html.contains('Response body')
        html.contains('\n')
        html.contains('&quot;error&quot;: &quot;&lt;script&gt;alert(1)&lt;/script&gt;')
        html.contains('[REDACTED]')
        !html.contains('id-secret')
        !html.contains('alice@example.org')
        !html.contains('<script>')
    }
}
