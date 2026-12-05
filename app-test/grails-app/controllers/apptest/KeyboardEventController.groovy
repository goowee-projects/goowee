package apptest

import goowee.elements.ElementsController
import goowee.security.SecurityService

class KeyboardEventController implements ElementsController {

    SecurityService securityService

    /**
     * Handles the value sent by the page's {@code PageKeyboardEvent} component when a scanner
     * reading is detected. {@code scannedValue} contains the buffered scanner value. This
     * example treats it as a physical user ID:
     * if it matches a user, it displays the logout action; otherwise, it redisplays the page.
     */
    def onScan() {
        String physicalId = scannedValue
        def user = securityService.getUserByPhysicalId(physicalId)
        if (user) {
            display controller: 'authentication', action: 'logout'
            return
        }

        display
    }
}
