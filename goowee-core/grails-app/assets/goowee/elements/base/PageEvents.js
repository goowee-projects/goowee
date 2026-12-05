let PageEvents_previousTops = [];
let PageEvents_events = [];

class PageEvents {

    static get previousTops() { return PageEvents_previousTops }
    static set previousTops(value) { PageEvents_previousTops = value }
    static get events() { return PageEvents_events }
    static set events(value) { PageEvents_events = value }

    static initialize() {
        $(window).off('scroll.pageEvents resize.pageEvents');
        PageEvents.refresh();

        if (PageEvents.events.length > 0) {
            $(window)
                .on('scroll.pageEvents', PageEvents.onScroll)
                .on('resize.pageEvents', PageEvents.onResize);
        }
    }

    static onResize() {
        PageEvents.onScroll();
    }

    static refresh() {
        PageEvents.events = PageEvents.getEvents();
        PageEvents.previousTops = PageEvents.events.map((event) => {
            let $element = Elements.getElement(event.component);
            return $element.exists() ? $element[0].getBoundingClientRect().top : null;
        });
    }

    static onScroll() {
        let events = PageEvents.events;
        let topOffset = PageEvents.getTopOffset();

        for (let index = 0; index < events.length; index++) {
            let event = events[index];
            let $element = Elements.getElement(event.component);
            if (!$element.exists()) {
                PageEvents.previousTops[index] = null;
                continue;
            }

            let elementRect = $element[0].getBoundingClientRect();
            if (elementRect.height === 0) {
                PageEvents.previousTops[index] = null;
                continue;
            }

            let previousTop = PageEvents.previousTops[index];
            let currentTop = elementRect.top;
            let crossedDown = previousTop > topOffset && currentTop <= topOffset;
            let crossedUp = previousTop <= topOffset && currentTop > topOffset;
            let passed = (event.event === 'scrolldown' && crossedDown)
                || (event.event === 'scrollup' && crossedUp)
                || (event.event === 'scrollany' && (crossedDown || crossedUp));

            if (previousTop != null && passed) {
                let componentEvent = {...event};
                delete componentEvent.component;
                Transition.submit(componentEvent);
            }

            PageEvents.previousTops[index] = currentTop;
        }
    }

    static getEvents() {
        let events = PageEvents.getEventsFromElement(Page.$self);
        let $components = Page.$self.find('[data-21-component]');

        for (let element of $components) {
            let $element = $(element);
            let componentId = Component.getId($element);
            events.push(...PageEvents.getEventsFromElement($element, componentId));
        }

        return events;
    }

    static getEventsFromElement($element, componentId = null) {
        let events = Component.getEvents($element);
        return ['scrollup', 'scrolldown', 'scrollany']
            .filter((eventName) => events[eventName])
            .map((eventName) => {
                let componentEvent = events[eventName];
                let params = componentEvent.params ?? {};
                let scrollEvent = {
                    ...componentEvent,
                    event: eventName,
                    component: params._21ScrolledComponentId?.value ?? componentId,
                    params: {...params},
                };
                return scrollEvent;
            })
            .filter((scrollEvent) => scrollEvent.component);
    }

    static getTopOffset() {
        if (PageStickyBox.isActive) {
            return PageStickyBox.$self[0].getBoundingClientRect().bottom;
        }

        let $navbar = $('#shell-navbar');
        return $navbar.exists() ? Math.max(0, $navbar[0].getBoundingClientRect().bottom) : 0;
    }

}
