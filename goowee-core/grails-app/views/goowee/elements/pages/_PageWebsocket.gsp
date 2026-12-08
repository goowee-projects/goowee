<!doctype html>
<html lang="${c.locale}">
<head>
    <page:header component="${c}" />
    <page:colors component="${c}"/>
</head>

<body data-21-page="${c.className}"
      data-21-id="${c.id}"
      data-21-events="${c.eventsAsJSON}"
>
    <page:loading />

    <div class="ps-3 pe-3">
        <render:component instance="${c.content}" />
    </div>

    <page:footer component="${c}" />
    <page:initialize />
</body>
</html>

