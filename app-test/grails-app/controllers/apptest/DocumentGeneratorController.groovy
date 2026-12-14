package apptest

import goowee.commons.document.DocumentGeneratorData
import goowee.elements.ElementsController
import goowee.elements.components.Button
import goowee.elements.contents.ContentForm
import goowee.elements.controls.Checkbox
import goowee.elements.controls.Select
import goowee.printing.DocumentGeneratorService
import goowee.security.SecurityService
import goowee.tenant.TenantService
import grails.plugin.springsecurity.annotation.Secured
import groovy.util.logging.Slf4j

@Slf4j
@Secured(['ROLE_USER', /* other ROLE_... */])
class DocumentGeneratorController implements ElementsController {

    SecurityService securityService
    TenantService tenantService
    DocumentGeneratorService documentGeneratorService

//    def handleException(Exception e) {
//        // Display a popup message instead of the "Error" screen
//        log.error LogUtils.logStackTrace(e)
//        display exception: e
//    }

    def index() {
        def c = createContent(ContentForm)
        c.header.removeNextButton()
        c.form.with {
            addField(
                class: Select,
                id: 'template',
                optionsFromList: documentGeneratorService.listAvailableTemplates(),
                help: 'documentGenerator.template.help',
                renderTextPrefix: false,
                cols: 6,
            )
            addField(
                class: Checkbox,
                id: 'pdf',
                defaultValue: true,
                cols: 6,
            )
            addField(
                class: Button,
                id: 'generate',
                action: 'generate',
                icon: 'fa-file-pdf',
                targetNew: true,
            )
        }

        display content: c, modal: true
    }

    def generate() {
        String language = securityService.getCurrentUser(true).language
        DocumentGeneratorData data = new DocumentGeneratorData()
        data.pdf = params.pdf
        data.title = message('documentGenerator.sample.title')
        def model = 'FIAT PANDA'
        data.fields = [
            'cognome': 'MARIO',
            'nome'   : 'ROSSI',
            'data'   : '01/06/2025',
            'modello': "${model}".toString(),
            'targa'  : 'FX 555 FC',
        ]

        def postcode = '30020'
        def person = [
            [name: 'Mario Rossi', address: 'Via del Lupo, 14', postcode: postcode],
            [name: 'Giuseppe Verdi', address: 'Via del Lupo, 73', postcode: postcode],
        ]
        data.addTable('person', person)

//                data.addImage('image2', tenantService.publicDir + 'brand/login-background.jpg')
//                data.addImage('image2', tenantService.publicDir + 'brand/login-background.jpg', true)
//                data.addImageScaleWidth('image2', tenantService.publicDir + 'brand/login-background.jpg', 300)
//                data.addImageScaleHeight('image2', tenantService.publicDir + 'brand/login-background.jpg', 100)

        data.addImageDataMatrix('image1', '1234567890', 100, 100)
        data.addImage('image2', tenantService.currentTenantPublicDir + 'brand/login-background.jpg', 600, 200)
        data.addImageQRCode('image3', '1234567890', 100, 100)

        String documentFilename = data.pdf ? "${params.template}.pdf" : "${params.template}.docx"
        def output = getDownloadOutputStream(documentFilename, true)
        documentGeneratorService.generateDocument(output, data, params.template, language)
    }
}
