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
package goowee.elements


import goowee.commons.utils.FileUtils
import goowee.elements.contents.ContentHeader
import goowee.elements.core.Component
import goowee.elements.core.Page
import goowee.elements.core.Transition
import goowee.elements.style.Color
import goowee.security.SecurityService
import goowee.tenant.TenantPropertyService
import goowee.tenant.TenantService
import grails.gorm.multitenancy.CurrentTenant
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j

/**
 * Provides page and content creation, session page storage, tenant setup, and file downloads.
 *
 * @author Gianluca Sartori
 */

@Slf4j
@CompileStatic
class PageService implements WebRequestAware, LinkGeneratorAware {

    SecurityService securityService
    TenantService tenantService
    TenantPropertyService tenantPropertyService
    TransitionService transitionService

    /**
     * Initializes the default tenant properties used by the application.
     */
    @CurrentTenant
    void tenantInstall() {
        String tenantId = tenantService.currentTenantId
        tenantPropertyService.setString('FAVICON', linkPublicResource(tenantId, 'brand/favicon.png', false))
        tenantPropertyService.setString('APPICON', linkPublicResource(tenantId, 'brand/appicon.png', false))

        tenantPropertyService.setString('KEYBOARD_EVENT_TRIGGER_KEY', 'Enter')
    }

    /**
     * Returns the main page stored in the current session.
     *
     * @return the session's main page, or {@code null} if none has been set
     */
    Page getMainPage() {
        return session['_21MainPage'] as Page
    }

    /**
     * Stores the main page in the current session.
     *
     * @param page the page to store
     */
    void setMainPage(Page page) {
        session['_21MainPage'] = page
    }

    /**
     * Creates and initializes an instance of the specified page class.
     *
     * @param clazz the page class to instantiate
     * @param args arguments used to initialize the page
     * @param <T> the page type
     * @return the initialized page instance
     */
    public <T> T createPage(Class<T> clazz, Map args = [:]) {
        if (!securityService.isLoggedIn()) {
            fontSize = tenantPropertyService.getNumber('FONT_SIZE', true) as Integer
            mobileFontSize = tenantPropertyService.getNumber('MOBILE_FONT_SIZE', true) as Integer
            guiStyle = tenantPropertyService.getString('GUI_STYLE', true)
        }
        return Component.createInstance(clazz, clazz.simpleName.toLowerCase(), initialize(args))
    }

    /**
     * Applies color overrides to an existing page, including the parsed RGB values used
     * by its rendered CSS. This is useful when the page is already stored in the session.
     *
     * @param page page instance to update
     * @param colorOverrides color property names and their values
     */
    void overrideColors(Page page, Map colorOverrides) {
        if (page == null || !colorOverrides) {
            return
        }

        if (colorOverrides.get('mainTextColor') != null) {
            page.mainTextColor = colorOverrides.mainTextColor as String
            page.mainTextColorInt = parseColor(page.mainTextColor)
        }
        if (colorOverrides.get('mainBackgroundColor') != null) {
            page.mainBackgroundColor = colorOverrides.mainBackgroundColor as String
            page.mainBackgroundColorInt = parseColor(page.mainBackgroundColor)
        }
        if (colorOverrides.get('mainForegroundColor') != null) {
            page.mainForegroundColor = colorOverrides.mainForegroundColor as String
            page.mainForegroundColorInt = parseColor(page.mainForegroundColor)
        }
        if (colorOverrides.get('frameTextColor') != null) {
            page.frameTextColor = colorOverrides.frameTextColor as String
            page.frameTextColorInt = parseColor(page.frameTextColor)
        }
        if (colorOverrides.get('frameBackgroundColor') != null) {
            page.frameBackgroundColor = colorOverrides.frameBackgroundColor as String
            page.frameBackgroundColorInt = parseColor(page.frameBackgroundColor)
        }
        if (colorOverrides.get('primaryTextColor') != null) {
            page.primaryTextColor = colorOverrides.primaryTextColor as String
            page.primaryTextColorInt = parseColor(page.primaryTextColor)
        }
        if (colorOverrides.get('primaryBackgroundColor') != null) {
            page.primaryBackgroundColor = colorOverrides.primaryBackgroundColor as String
            page.primaryBackgroundColorInt = parseColor(page.primaryBackgroundColor)
        }
        if (colorOverrides.get('primaryBackgroundColorAlpha') != null) {
            page.primaryBackgroundColorAlpha = colorOverrides.primaryBackgroundColorAlpha as Double
        }
        if (colorOverrides.get('secondaryTextColor') != null) {
            page.secondaryTextColor = colorOverrides.secondaryTextColor as String
            page.secondaryTextColorInt = parseColor(page.secondaryTextColor)
        }
        if (colorOverrides.get('secondaryBackgroundColor') != null) {
            page.secondaryBackgroundColor = colorOverrides.secondaryBackgroundColor as String
            page.secondaryBackgroundColorInt = parseColor(page.secondaryBackgroundColor)
        }
        if (colorOverrides.get('indicatorColor') != null) {
            page.indicatorColor = colorOverrides.indicatorColor as String
            page.indicatorColorInt = parseColor(page.indicatorColor)
        }
    }

    private List<Integer> parseColor(String value) {
        List<Integer> parsedColor = Color.hexToIntColor(value)
        if (parsedColor == null) {
            throw new IllegalArgumentException("Invalid color value '${value}'. Expected a hexadecimal color.")
        }
        return parsedColor
    }

    /**
     * Creates an instance of the specified content class and initializes its arguments.
     *
     * @param clazz the content class to instantiate
     * @param args arguments used to initialize the content
     * @param <T> the content type
     * @return the initialized content instance
     */
    public <T> T createContent(Class<T> clazz, Map args = [:]) {
        Map initializedArgs = initialize(args)
        Page page = mainPage
        if (!page) {
            page = request.getAttribute('_21MainPage') as Page
        }
        if (page) {
            initializedArgs.mainTextColor = page.mainTextColor
            initializedArgs.mainBackgroundColor = page.mainBackgroundColor
            initializedArgs.mainForegroundColor = page.mainForegroundColor
            initializedArgs.frameTextColor = page.frameTextColor
            initializedArgs.frameBackgroundColor = page.frameBackgroundColor
            initializedArgs.primaryTextColor = page.primaryTextColor
            initializedArgs.primaryBackgroundColor = page.primaryBackgroundColor
            initializedArgs.primaryBackgroundColorAlpha = page.primaryBackgroundColorAlpha
            initializedArgs.secondaryTextColor = page.secondaryTextColor
            initializedArgs.secondaryBackgroundColor = page.secondaryBackgroundColor
            initializedArgs.indicatorColor = page.indicatorColor
        }
        return Component.createInstance(clazz, clazz.simpleName.toLowerCase(), initializedArgs)
    }

    /**
     * Adds tenant-configured visual and keyboard settings to the supplied arguments.
     *
     * @param args arguments to enrich with tenant settings
     * @return the supplied map with tenant settings added
     */
    private Map initialize(Map args) {
        /**
         * Defines the style of the icons to use in the application. It's one of the styles available
         * in font awesome and can be one of the following: [fa-solid, fa-regular, fa-light, fa-thin, fa-duotone, fa-brand].
         * Defaults to 'fa-solid'
         *
         * See https://fontawesome.com/how-to-use/on-the-web/referencing-icons/basic-use
         */
        args.iconStyle = tenantPropertyService.getString('ICON_STYLE', true)
        args.favicon = tenantPropertyService.getString('FAVICON', true)
        args.appicon = tenantPropertyService.getString('APPICON', true)

        /** Colors */
        args.mainTextColor = tenantPropertyService.getString('MAIN_TEXT_COLOR', true)
        args.mainBackgroundColor = tenantPropertyService.getString('MAIN_BACKGROUND_COLOR', true)
        args.mainForegroundColor = tenantPropertyService.getString('MAIN_FOREGROUND_COLOR', true)
        args.frameTextColor = tenantPropertyService.getString('FRAME_TEXT_COLOR', true)
        args.frameBackgroundColor = tenantPropertyService.getString('FRAME_BACKGROUND_COLOR', true)
        args.primaryTextColor = tenantPropertyService.getString('PRIMARY_TEXT_COLOR', true)
        args.primaryBackgroundColor = tenantPropertyService.getString('PRIMARY_BACKGROUND_COLOR', true)
        args.primaryBackgroundColorAlpha = (Double) tenantPropertyService.getNumber('PRIMARY_BACKGROUND_COLOR_ALPHA', true)
        args.secondaryTextColor = tenantPropertyService.getString('SECONDARY_TEXT_COLOR', true)
        args.secondaryBackgroundColor = tenantPropertyService.getString('SECONDARY_BACKGROUND_COLOR', true)
        args.indicatorColor = tenantPropertyService.getString('INDICATOR_COLOR', true)

        Map keyboardEventArgs = args.keyboardEvent as Map ?: [:]
        args.keyboardEvent = keyboardEventArgs + [
            triggerKey: tenantPropertyService.getString('KEYBOARD_EVENT_TRIGGER_KEY'),
        ]

        return args
    }

    /**
     * Creates a content header using the default content initialization.
     *
     * @return a new content header
     */
    ContentHeader createContent() {
        return createContent(ContentHeader)
    }

    /**
     * Creates a transition using the transition service.
     *
     * @return a new transition
     */
    Transition createTransition() {
        return transitionService.createTransition()
    }

    /**
     * Prepares the HTTP response for a file download and returns its output stream.
     *
     * @param pathname path used to determine the response filename and media type
     * @param inline whether the browser should display the file inline instead of downloading it
     * @return the response output stream
     */
    OutputStream getDownloadOutputStream(String pathname, Boolean inline = false) {
        String filename = FileUtils.stripFilename(pathname)
        String contentDisposition = inline ? 'inline' : 'attachment'
        response.setHeader('Content-disposition', contentDisposition + '; filename=' + filename)

        String mimeType = getMimeType(filename)
        response.setContentType(mimeType)

        grailsWebRequest.setRenderView(false)

        return response.outputStream
    }

    /**
     * Writes the file at the given path to the response, or sets the response status to 404 if it is missing.
     *
     * @param pathname path of the file to send
     * @param inline whether the browser should display the file inline instead of downloading it
     */
    void download(String pathname, Boolean inline = false) {
        File file = new File(pathname)

        if (file.exists()) {
            OutputStream out = getDownloadOutputStream(pathname, inline)
            out.write(file.bytes)
            out.close()

        } else {
            response.status = 404
        }
    }

    /**
     * Determines the media type associated with a file name.
     *
     * @param pathname file path whose name is used to determine the media type
     * @return the media type, or {@code null} if it cannot be determined
     */
    private String getMimeType(String pathname) {
        File file = new File(pathname)
        FileNameMap fileNameMap = URLConnection.getFileNameMap()
        return fileNameMap.getContentTypeFor(file.getName())
    }

    /**
     * Returns the icon style cached in the session, loading it from tenant properties when absent.
     *
     * @return the configured Font Awesome icon style
     */
    String getIconStyle() {
        String result = session['iconStyle']

        if (!result) {
            result = tenantPropertyService.getString('ICON_STYLE')
            session['iconStyle'] = result
        }

        return result
    }
}
