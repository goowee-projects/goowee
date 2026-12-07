package template

import goowee.application.GooweeApplication

class BootStrap {

    GooweeApplication gooweeApplication
    TenantDevInstallService tenantDevInstallService
    TenantInstallService tenantInstallService

    def init = {

        gooweeApplication.onTenantDevInstall { Stirng tenantId ->
            tenantDevInstallService.install()
        }

        gooweeApplication.onTenantInstall { Stirng tenantId ->
            tenantInstallService.install()
        }

        gooweeApplication.onInit {
            // Register features, prettyPrinters, credits
        }
    }

}
