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
package goowee.elements.pages

import goowee.elements.components.Button
import goowee.elements.components.ImageFit
import goowee.elements.components.Form
import goowee.elements.components.Image
import goowee.elements.components.ImageTag
import goowee.elements.components.Label
import goowee.elements.components.Link
import goowee.elements.controls.PasswordField
import goowee.elements.controls.TextField
import goowee.elements.core.Page
import goowee.elements.style.TextAlign
import goowee.security.AuthenticationProviderType
import groovy.transform.CompileStatic

/**
 * @author Gianluca Sartori
 */

@CompileStatic
class Login extends Page {

    String copy
    String registerUrl
    String passwordRecoveryUrl
    String googleLoginUrl
    List<Map> oidcProviders = []
    String tenantId

    String backgroundImage

    Boolean rememberMeEnabled
    Boolean phisicalIdEnabled
    Form form

    Login(Map args) {
        super(args)

        keyboardEvent.enabled = false
        rememberMeEnabled = args.rememberMeEnabled as Boolean ?: false
        phisicalIdEnabled = args.phisicalIdEnabled != null
            ? args.phisicalIdEnabled
            : false

        copy = args.copy
        registerUrl = args.registerUrl
        passwordRecoveryUrl = args.passwordRecoveryUrl
        googleLoginUrl = args.googleLoginUrl
        oidcProviders = (args.oidcProviders ?: []) as List<Map>
        tenantId = args.tenantId as String

        backgroundImage = args.backgroundImage

        form = createComponent(Form, 'loginForm')
        form.with {
            addField(
                class: Image,
                id: 'logo',
                image: args.logoImage,
                tag: ImageTag.BOTTOM_CENTER,
                tagText: args.logoTag,
                fit: ImageFit.FULL,
                padding: .5,
                displayLabel: false,
            )
            addField(
                class: TextField,
                id: 'username',
                placeholder: 'authentication.username.placeholder',
                displayLabel: false,
            )
            addField(
                class: PasswordField,
                id: 'password',
                icon: '',
                placeholder: 'authentication.password.placeholder',
                displayLabel: false,
            )
            addField(
                class: Button,
                id: 'login',
                action: 'authenticate',
                submit: 'form',
                displayLabel: false,
                stretch: true,
                primary: true,
            )
            if (googleLoginUrl) {
                addField(
                    class: Button,
                    id: 'googleLogin',
                    url: googleLoginUrl,
                    direct: true,
                    label: 'authentication.google.login',
                    displayLabel: false,
                    stretch: true,
                )
            }
            if (passwordRecoveryUrl) {
                addField(
                    class: Link,
                    id: 'passwordRecoveryLink',
                    url: passwordRecoveryUrl,
                    direct: false,
                    textAlign: TextAlign.CENTER,
                    displayLabel: false,
                    cssClass: 'w-100',
                )
            }
            if (registerUrl) {
                addField(
                    class: Button,
                    id: 'register',
                    url: registerUrl,
                    direct: false,
                    label: '',
                )
            }
            if (copy) {
                addField(
                    class: Label,
                    id: 'copy',
                    html: copy,
                    textAlign: TextAlign.CENTER,
                    displayLabel: false,
                )
            }
            for (Map provider in oidcProviders) {
                AuthenticationProviderType providerType = provider.providerType as AuthenticationProviderType
                addField(
                    class: Button,
                    id: "oidcLogin${providerType.name().capitalize()}",
                    url: provider.url as String,
                    direct: true,
                    text: provider.name as String,
                    icon: oidcProviderIcon(providerType),
                    backgroundColor: oidcProviderBackgroundColor(providerType),
                    textColor: oidcProviderTextColor(providerType),
                    displayLabel: false,
                    stretch: true,
                )
            }
        }
    }

    @Override
    String getPropertiesAsJSON(Map properties = [:]) {
        Map thisProperties = [
            phisicalIdEnabled: phisicalIdEnabled,
            rememberMeEnabled: rememberMeEnabled,
        ]
        return super.getPropertiesAsJSON(thisProperties + properties)
    }

    private static String oidcProviderIcon(AuthenticationProviderType providerType) {
        switch (providerType) {
            case AuthenticationProviderType.OIDC_GOOGLE: return 'fa-brands fa-google'
            case AuthenticationProviderType.OIDC_MS_ENTRA: return 'fa-brands fa-microsoft'
            case AuthenticationProviderType.OIDC_SAP_IAS: return 'fa-bookmark'
            default: return 'fa-brands fa-openid'
        }
    }

    private static String oidcProviderTextColor(AuthenticationProviderType providerType) {
        switch (providerType) {
            case AuthenticationProviderType.OIDC_GOOGLE: return '#333333'
            case AuthenticationProviderType.OIDC_MS_ENTRA: return '#ffffff'
            case AuthenticationProviderType.OIDC_SAP_IAS: return '#ffffff'
        }
    }

    private static String oidcProviderBackgroundColor(AuthenticationProviderType providerType) {
        switch (providerType) {
            case AuthenticationProviderType.OIDC_GOOGLE: return '#F5F6F7'
            case AuthenticationProviderType.OIDC_MS_ENTRA: return '#00A4EF'
            case AuthenticationProviderType.OIDC_SAP_IAS: return '#0070F2'
        }
    }

}
