<g:if test="${c.tag != null || c.cssStyle || (c.keepAspectRatio && c.fit && c.fit.name() != 'FULL')}">
    <span class="component-image-wrapper ${c.tag != null ? 'image-tag-' + c.tag.name().toLowerCase().replace('_', '-') : ''} ${c.keepAspectRatio && c.fit ? 'image-fit image-fit-' + c.fit.name().toLowerCase().replace('_', '-') : ''}"
          ${c.cssStyle ? raw('style="' + c.cssStyle + '"') : ''}>
</g:if>
<img class="component-image w-100 ${c.keepAspectRatio ? (c.fit ? 'image-fit image-fit-' + c.fit.name().toLowerCase().replace('_', '-') : '') : 'image-stretch'} ${c.hasEvent('click') ? 'clickable' : ''} ${c.cssClass}"
     data-21-component="${c.className}"
     data-21-id="${c.id}"
     data-21-properties="${c.propertiesAsJSON}"
     data-21-events="${c.eventsAsJSON}"
     src="${c.image}"
/>
<g:if test="${c.tag != null || c.cssStyle || (c.keepAspectRatio && c.fit && c.fit.name() != 'FULL')}">
    <g:if test="${c.tag != null}">
        <span class="component-image-tag badge" style="${c.tagCssStyle.encodeAsHTML()}">${c.tagText ?: ''}</span>
    </g:if>
    </span>
</g:if>
