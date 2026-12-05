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
package goowee.elements.core

import grails.web.servlet.mvc.GrailsParameterMap
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.grails.web.util.WebUtils

/**
 * Base class for all full-page layouts in the Elements framework.
 * <p>
 * A {@code Page} is the root {@link Component} rendered when the browser performs a full
 * page load or refresh. It provides the common infrastructure shared by every page layout:
 * </p>
 * <ul>
 *     <li>A {@link PageKeyboardEvent} component for global keyboard-hotkey and barcode-scanner handling.</li>
 *     <li>A {@link PageModal} for displaying modal dialogs.</li>
 *     <li>A {@link PageMessageBox} for displaying informational, error, and confirmation messages.</li>
 *     <li>A transient {@link PageContent} slot that holds the main body content injected by the
 *         current controller action.</li>
 *     <li>Browser tab and launcher icon configuration ({@code favicon}, {@code appicon}).</li>
 * </ul>
 * <p>
 * Concrete subclasses define the visual shell (navigation, sidebars, etc.) by extending this class
 * and providing a corresponding GSP view under {@code /goowee/elements/pages/}.
 * </p>
 *
 * @author Gianluca Sartori
 */

@Slf4j
@CompileStatic
abstract class Page extends Component {

    private static final String SCROLL_EVENTS_REQUEST_ATTRIBUTE = '_21ScrollEvents'

    /** The modal dialog container for this page. */
    PageModal modal

    /** The message box used to display info, error, and confirmation messages. */
    PageMessageBox messageBox

    /** The global keyboard listener for this page. */
    PageKeyboardEvent keyboardEvent

    /**
     * The main content area of the page. This is transient (not serialised to the session)
     * and is set by the controller action on each request.
     */
    transient PageContent content

    private transient List<Map<String, String>> scrollEvents = []

    /** The path or URL of the browser tab favicon. */
    String favicon

    /** The path or URL of the application icon (e.g. used on mobile home-screen launchers). */
    String appicon

    /**
     * Creates a {@code Page} from the given argument map.
     * All {@link Component} arguments are supported, plus:
     * <ul>
     *     <li>{@code favicon} — browser tab icon path or URL</li>
     *     <li>{@code appicon} — application launcher icon path or URL</li>
     *     <li>{@code keyboardEvent} — a nested map of {@link PageKeyboardEvent} constructor arguments</li>
     * </ul>
     *
     * @param args map of page properties
     */
    Page(Map args = [:]) {
        super(args)

        viewPath = '/goowee/elements/pages/'

        modal = addComponent(PageModal, 'modal', args)
        messageBox = addComponent(PageMessageBox, 'messageBox', args)
        keyboardEvent = addComponent(PageKeyboardEvent, 'keyboardEvent', args.keyboardEvent as Map)

        favicon = args.favicon
        appicon = args.appicon
    }

    void setContent(PageContent content) {
        replacePageScrollEvents()
        this.scrollEvents = getRequestScrollEvents()
        this.@content = content
        applyScrollEvents(content)
    }

    private List<Map<String, String>> getRequestScrollEvents() {
        List<Map<String, String>> requestScrollEvents = request.getAttribute(SCROLL_EVENTS_REQUEST_ATTRIBUTE) as List<Map<String, String>>
        if (requestScrollEvents == null) {
            requestScrollEvents = []
            request.setAttribute(SCROLL_EVENTS_REQUEST_ATTRIBUTE, requestScrollEvents)
        }

        return requestScrollEvents
    }

    private void replacePageScrollEvents() {
        for (String eventName in ['scrollup', 'scrolldown', 'scrollany']) {
            ComponentEvent pageEvent = getEvent(eventName)
            if (pageEvent?.params?.containsKey('_21ScrolledComponentId')) {
                removeEvent(eventName)
            }
        }
    }

    /**
     * Returns the id of the component whose scroll event triggered the current request.
     *
     * @return the scrolled component id, or {@code null} when the request was not triggered by a scroll event
     */
    String getScrolledComponentId() {
        GrailsParameterMap params = WebUtils.retrieveGrailsWebRequest().params
        return params._21ScrolledComponentId as String
    }

    /**
     * Returns the value of the component whose scroll event triggered the current request,
     * when that component is a {@link Control}.
     *
     * @return the scrolled control value, or {@code null} if the component is not a control
     */
    Object getScrolledComponentValue() {
        String componentId = getScrolledComponentId()
        if (!componentId) {
            return null
        }

        Control control = content?.findControl(componentId)
        if (!control) {
            control = findControl(componentId)
        }

        return control?.value
    }

    /**
     * Registers a named event to invoke when scrolling passes a component.
     * The component's top edge is used as the crossing point in either direction.
     * Use {@code scrollUp}, {@code scrollDown}, or {@code scrollAny} as the event name.
     * The event is attached to the target component so multiple components can use the same event.
     *
     * @param component id of the component to watch
     * @param event event name determining the scroll direction
     * @param action controller action to invoke when the component is passed
     */
    void onScroll(String component, String event, String action) {
        String eventName = event?.toLowerCase()
        if (!component) {
            throw new IllegalArgumentException("A component id is required to configure a page scroll event.")
        }
        if (!(eventName in ['scrollup', 'scrolldown', 'scrollany'])) {
            throw new IllegalArgumentException("A page scroll event name must be 'scrollUp', 'scrollDown', or 'scrollAny'.")
        }
        if (!action) {
            throw new IllegalArgumentException("An action is required to configure a page scroll event.")
        }

        Map<String, String> scrollEvent = [component: component, event: eventName, action: action]
        List<Map<String, String>> requestScrollEvents = getRequestScrollEvents()
        requestScrollEvents.removeAll { it.component == component && it.event == eventName }
        requestScrollEvents.add(scrollEvent)
    }

    private void applyScrollEvents(PageContent content) {
        if (!content) {
            return
        }

        for (Map<String, String> scrollEvent in scrollEvents) {
            applyScrollEvent(content, scrollEvent)
        }
    }

    private void applyScrollEvent(PageContent content, Map<String, String> scrollEvent) {
        String componentId = scrollEvent.component
        Component target = content?.findComponent(componentId)

        if (!target && content) {
            target = content.findControl(componentId)
        }

        if (!target) {
            target = findComponent(componentId)
        }

        if (!target) {
            target = findControl(componentId)
        }

        if (target) {
            target.on([
                event : scrollEvent.event,
                action: scrollEvent.action,
                params: [_21ScrolledComponentId: componentId],
            ])
        }
    }

    /**
     * Returns the global components registry used by GSP views to include the JavaScript and
     * CSS assets contributed by third-party Elements components (see {@code _Shell.gsp}).
     * <p><strong>Internal use only.</strong></p>
     *
     * @return the list of registered component asset identifiers
     */
    List<String> getComponentsRegistry() {
        return Elements.componentsRegistry
    }
}
