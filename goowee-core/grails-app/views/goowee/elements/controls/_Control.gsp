<div class="input-group" ${raw(c.buildInputGroupAttributes())}>
    <g:render template="${c.controlView}" model="${[c: c, attributes: attributes]}" />
</div>
