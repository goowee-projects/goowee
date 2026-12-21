/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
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
package goowee.application

import goowee.elements.core.Feature
import goowee.elements.core.Menu
import goowee.elements.pages.Shell
import goowee.elements.pages.ShellConfig
import goowee.elements.pages.ShellUserMenu
import goowee.security.SecurityService
import goowee.security.TUser
import goowee.tenant.TenantService
import goowee.utils.LocaleUtils
import grails.util.GrailsWebMockUtil
import grails.util.Holders
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.springframework.mock.web.MockServletContext
import org.springframework.web.context.support.GenericWebApplicationContext
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.servlet.i18n.SessionLocaleResolver
import spock.lang.Specification

class GooweeApplicationSpec extends Specification {

    private GenericWebApplicationContext applicationContext
    private MockedStatic<Holders> holders

    void 'explains the required bootstrap setup when onInit is missing'() {
        given:
        GooweeApplication service = new GooweeApplication()

        when:
        service.verifyInitialization()

        then:
        IllegalStateException error = thrown()
        error.message.contains('BootStrap.groovy')
        error.message.contains('import goowee.application.GooweeApplication')
        error.message.contains('GooweeApplication gooweeApplication')
        error.message.contains('gooweeApplication.onInit()')
    }

    void 'registers tenant development install closures'() {
        given:
        GooweeApplication service = new GooweeApplication()
        service.servletContext = new MockServletContext()

        when:
        service.onTenantDevInstall {}

        then:
        service.hasBootEvents('onTenantDevInstall')
    }

    void 'adds localized tenant language entries with existing flag assets'() {
        given:
        SecurityService service = new SecurityService()
        TenantService tenants = Stub()
        tenants.availableLanguages >> ['cs', 'cs_CZ', 'zh_TW']
        tenants.getDefaultLanguage() >> 'en'
        service.tenantService = tenants

        ShellConfig config = new ShellConfig()
        config.features.user = new Feature([:])
        Shell shell = Stub()
        shell.config >> config
        def webRequest = GrailsWebMockUtil.bindMockWebRequest()
        applicationContext = new GenericWebApplicationContext()
        applicationContext.refresh()
        holders = Mockito.mockStatic(Holders, Mockito.CALLS_REAL_METHODS)
        holders.when({ Holders.applicationContext }).thenReturn(applicationContext)
        ShellUserMenu menu = new ShellUserMenu(id: 'userMenu', shell: shell)
        shell.userMenu >> menu
        TUser user = new TUser(language: 'zh_TW')

        when:
        def initializeLanguages = SecurityService.getDeclaredMethod('initializeLanguages', TUser, Shell)
        initializeLanguages.accessible = true
        initializeLanguages.invoke(service, user, shell)

        then:
        List<Menu> languageItems = menu.items.findAll { !it.separator }
        languageItems*.params*.id == ['cs', 'cs_CZ', 'zh_TW']
        languageItems.every { new File('grails-app/assets/goowee/' + it.image).isFile() }
        languageItems.find { it.params?.id == 'cs' }.image == 'libs/flags/cs_cz.svg'
        languageItems.find { it.params?.id == 'zh_TW' }.image == 'libs/flags/tw.svg'
        menu.items.findAll { it.separator }.size() == 1
        Locale selectedLocale = webRequest.session.getAttribute(SessionLocaleResolver.LOCALE_SESSION_ATTRIBUTE_NAME) as Locale
        selectedLocale.language == 'zh'
        selectedLocale.country == 'TW'
        LocaleUtils.getFlagCode('zh_TW') == 'tw'
    }

    void cleanup() {
        RequestContextHolder.resetRequestAttributes()
        holders?.close()
        applicationContext?.close()
    }

}
