<g:if test="${c.tag}">
    <span class="component-image-tag-wrapper image-tag-${c.tagPlacement.name().toLowerCase().replace('_', '-')} ${c.keepAspectRatio && c.fitWidth ? 'image-fit-width image-fit-width-' + c.fitWidth.name().toLowerCase() : ''}">
</g:if>
<img class="component-image w-100 ${c.keepAspectRatio ? (c.fitWidth ? 'image-fit-width image-fit-width-' + c.fitWidth.name().toLowerCase() : '') : 'image-stretch'} ${c.hasEvent('click') ? 'clickable' : ''} ${c.cssClass}"
     data-21-component="${c.className}"
     data-21-id="${c.id}"
     data-21-properties="${c.propertiesAsJSON}"
     data-21-events="${c.eventsAsJSON}"
     src="${c.image}"
     ${c.cssStyle ? raw('style="' + c.cssStyle + '"') : ''}
/>
<g:if test="${c.tag}">
        <span class="component-image-tag badge" style="${c.tagCssStyle.encodeAsHTML()}">${c.tag}</span>
    </span>
</g:if>
