# Connection Sources

If users ask for a connection to a database DO NOT configure it in `application.yml`. Instead install it in `BootStrap.groovy` in the `gooweeApplication.onInstall()` closure with `ConnectionSourceService.create()`. Then use the `ConnectionSourceService` API to retrive the `DataSource` object in Services.
