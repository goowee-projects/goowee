<div id="${c.id}"
     class="component-grid mt-${c.spacing} mb-${c.spacing} ${c.tag ? 'component-grid-tag' : ''}"
     data-21-component="${c.className}"
     data-21-id="${c.id}"
     data-21-properties="${c.propertiesAsJSON}"
     data-21-events="${c.eventsAsJSON}"
>
    <div class="row g-${c.spacing}">
        <g:each var="column" in="${c.components}">
            <div class="grid-column ${column.breakpoints} ${column.scrollable ? 'scrollable' : ''} ${column.hasEvent('click') ? 'clickable' : ''}"
                 style="${column.rowsCssStyle}"
                 data-21-id="${column.id}"
                 data-21-component="${column.className}"
                 data-21-properties="${column.propertiesAsJSON}"
                 data-21-events="${column.eventsAsJSON}">
                <div class="grid-column-content ${c.cssClass}"
                     ${column.cssStyleColors ? raw('style="' + column.cssStyleColors + '"') : ''}>
                    <render:componentList instance="${column}" wrapMultiline="true"/>
                </div>
            </div>
        </g:each>
    </div>
</div>
