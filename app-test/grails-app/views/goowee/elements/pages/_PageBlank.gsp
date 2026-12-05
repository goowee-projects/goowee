<!doctype html>
<html lang="${c.locale}">
<head>
    <%-- Header --%>
    <page:header component="${c}" />

    <%-- Colors --%>
    <page:colors component="${c}"/>
</head>

<body data-21-page="${c.className}"
      data-21-id="${c.id}"
      data-21-events="${c.eventsAsJSON}"
>

    <page:loading />

    <div class="p-3">
        <render:component instance="${c.content}" />
    </div>

    <%-- Footer --%>
    <page:footer component="${c}" />

    <%-- Page Init --%>
    <page:initialize />

</body>
</html>

