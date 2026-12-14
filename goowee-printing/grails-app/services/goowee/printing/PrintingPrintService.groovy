/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.printing

import goowee.commons.utils.ExportUtils
import goowee.commons.utils.FileUtils
import goowee.elements.LinkGeneratorAware

import goowee.tenant.TenantService
import grails.gorm.DetachedCriteria
import grails.gorm.multitenancy.CurrentTenant
import grails.gorm.transactions.Transactional
import groovy.contracts.Requires
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject

import java.awt.*
import java.util.List

@CurrentTenant
@CompileStatic
class PrintingPrintService implements LinkGeneratorAware {

    TenantService tenantService
    PrintingPrinterService printingPrinterService

    void printWithNiceLabel(Serializable printerId, List recordset, List columns, String template, Integer quantity, Closure exporter = {}) {
        if (!recordset)
            return

        String filename = template + FileUtils.getFilenameTimestamp('YYYYMMddHHmmss') + '.csv'
        ExportUtils.toCsv(printQueueDirectory + filename, recordset, columns, [:], exporter)

        create(
                failOnError: true,
                quantity: quantity,
                type: PrintingPrintType.NICE_LABEL,
                printer: printerId,
                filename: filename,
                template: template + '.nlbl',
                printed: false,
        )
    }

    void printPdf(Serializable printerId, String pathname, Integer quantity = 1, Boolean moveToPrintQueue = true) {
        if (moveToPrintQueue) {
            FileUtils.moveFileToDirectory(pathname, printQueueDirectory)
        } else {
            FileUtils.copyFileToDirectory(pathname, printQueueDirectory)
        }

        String filename = FileUtils.stripFilename(pathname)
        create(
                failOnError: true,
                quantity: quantity,
                type: PrintingPrintType.PDF,
                printer: printerId,
                filename: filename,
                printed: false,
        )
    }

    void printPdf(String pathname, Integer quantity = 1) {
        TPrintingPrinter printer = printingPrinterService.defaultPrinter
        printPdf(printer.id, pathname, quantity)
    }

    List getPrintQueue(TPrintingAgent printingAgent) {
        List printerList = []
        for (TPrintingPrinter printer in printingPrinterService.list(printingAgent: printingAgent.id, enabled: true)) {
            def prints = list([printer: printer.id, printed: false])
            if (!prints)
                continue

            def queue = []
            for (print in prints) {
                queue.add([
                        id      : print.id,
                        quantity: print.quantity,
                        type    : print.type as String,
                        filename: print.filename,
                        template: print.template,
                ])
            }
            printerList.add([
                    name: printer.name,
                    width: printer.width,
                    height: printer.height,
                    leftMargin: printer.leftMargin,
                    topMargin: printer.topMargin,
                    orientation: printer.orientation,
                    queue: queue,
            ])
        }
        return printerList
    }

    // Compila dinamicamente perché i calcoli non sono tipati bene e in statico si rompe
    @CompileDynamic
    String printTestPage(Serializable printerId, Boolean print = true) {
        String filename = "test-page-${FileUtils.getFilenameTimestamp('yyMMddHHmmss')}.pdf"
        String pathname = printQueueDirectory + filename

        TPrintingPrinter printer = printingPrinterService.get(printerId)
        PDDocument doc = new PDDocument()
        PDPage page = createPdfPage(printer)
        doc.addPage(page)
        PDPageContentStream stream = new PDPageContentStream(doc, page)

        stream.setNonStrokingColor(Color.BLACK)

        Float width = page.mediaBox.width
        Float height = page.mediaBox.height

        Float mmRect = mmToPt(2f)
        Float xRect = width - mmRect as Float
        Float yRect = height - mmRect as Float
        stream.addRect(0, 0, mmRect, mmRect)
        stream.addRect(0, yRect, mmRect, mmRect)
        stream.addRect(xRect, yRect, mmRect, mmRect)
        stream.addRect(xRect, 0, mmRect, mmRect)

        Float mmLine = mmToPt(1f)
        Float xLine = width - mmLine as Float
        Float yLine = height - mmLine as Float
        stream.addRect(0, 0, mmLine, height)
        stream.addRect(0, yLine, width, mmLine)
        stream.addRect(xLine, 0, mmLine, height)
        stream.addRect(0, 0, width, mmLine)

        Float wCross = width / 2 as Float
        Float hCross = height / 2 as Float
        Float mmCross = mmLine / 2 as Float
        Float xvCross = wCross - mmCross as Float
        Float xhCross = width / 4 as Float
        Float yvCross = height / 4 as Float
        Float yhCross = hCross - mmCross as Float
        stream.addRect(xvCross, yvCross, mmLine, hCross)
        stream.addRect(xhCross, yhCross, wCross, mmLine)

        stream.fill()

        Float cs = calcSize(width)
        Float size1 = 24 / cs as Float
        Float size2 = 16 / cs as Float
        Float margin1 = 10 / cs as Float
        Float margin2 = 25 / cs as Float
        Float margin3 = 40 / cs as Float
        writeCentered stream, doc, 'Test Page', size1, margin1
        imageCentered stream, doc, tenantService.currentTenantPublicDir + 'brand/avatar.png', size2, size2, margin2
        writeCentered stream, doc, 'goowee.org', size2, margin3

        stream.close()
        doc.save(pathname)
        doc.close()

        if (print) {
            printPdf(printer.id, pathname)
        }

        return pathname
    }

    PDPage createPdfPage(TPrintingPrinter printer = null) {
        Float width = PrinterFormat.DEFAULT_WIDTH
        Float height = PrinterFormat.DEFAULT_HEIGHT
        Integer rotation = PrinterFormat.DEFAULT_ROTATION
        if (!printer) {
            printer = printingPrinterService.defaultPrinter
        }
        if (printer) {
            rotation = printer.rotation
            if (rotation in [90, 270]) {
                width = printer.height
                height = printer.width
            } else {
                width = printer.width
                height = printer.height
            }
        }
        PDPage page = new PDPage(new PDRectangle(mmToPt(width), mmToPt(height)))
        if (rotation) page.setRotation(rotation)
        return page
    }

    private static Float mmToPt(Float mm) {
        return (mm * (72.0f / 25.4f)) as Float
    }

    private static void writeCentered(PDPageContentStream stream, PDDocument doc, String text, Float fontSize, Float marginTop) {
        PDRectangle mediaBox = doc.getPage(0).mediaBox
        PDType1Font font = PDType1Font.HELVETICA_BOLD
        Float titleWidth = font.getStringWidth(text) / 1000 * fontSize as Float
        Float titleHeight = font.fontDescriptor.fontBoundingBox.height / 1000 * fontSize as Float
        Float x = (mediaBox.width - titleWidth) / 2 as Float
        Float y = mediaBox.height - mmToPt(marginTop) - titleHeight as Float

        stream.beginText()
        stream.setFont(font, fontSize)
        stream.newLineAtOffset(x, y)
        stream.showText(text)
        stream.endText()
    }

    private static void imageCentered(PDPageContentStream stream, PDDocument doc, String imagePath, Float width, Float height, Float marginTop) {
        PDRectangle mediaBox = doc.getPage(0).mediaBox
        Float widthInPoints = mmToPt(width)
        Float heightInPoints = mmToPt(height)
        Float x = (mediaBox.width - widthInPoints) / 2 as Float
        Float y = mediaBox.height - mmToPt(marginTop) - heightInPoints as Float
        PDImageXObject image = PDImageXObject.createFromFile(imagePath, doc)

        stream.drawImage(image, x, y, widthInPoints, heightInPoints)
    }

    @CompileDynamic
    private static Float calcSize(Float x) {
        if (x == 0) return 1

        return Math.round(30.4 / Math.pow(x, 0.638) * 2.8 * 10) / 10
    }

    String getPrintQueueDirectory() {
        return tenantService.getCurrentTenantPublicDir() + 'print/'
    }

    String getTenantPrintQueueDirectory() {
        return getPrintQueueDirectory()
    }

    /**
     * Use getPrintQueueDirectory()
     */
    @Deprecated
    String getPrintDirectory() {
        return getPrintQueueDirectory()
    }

    @CompileDynamic
    private DetachedCriteria<TPrintingPrint> buildQuery(Map filters) {
        def query = TPrintingPrint.where {}

        if (filters.id != null) query = query.where { id == filters.id }
        if (filters.printer != null) query = query.where { printer.id == filters.printer }
        if (filters.printed != null) query = query.where { printed == filters.printed }

        return query
    }

    TPrintingPrint get(Serializable id) {
        Map fetch = [
                printer : 'join',
        ]
        return buildQuery(id: id).get(fetch: fetch)
    }

    List<TPrintingPrint> list(Map filters = [:], Map params = [:]) {
        if (!params.sort) params.sort = 'id'

        params.fetch = [
                printer : 'join',
        ]

        def query = buildQuery(filters)
        return query.list(params)
    }

    Number count(Map filters = [:]) {
        def query = buildQuery(filters)
        return query.count()
    }

    @Transactional
    TPrintingPrint create(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TPrintingPrint obj = new TPrintingPrint(args)
        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    @CompileDynamic
    @Requires({ args.id })
    @Transactional
    TPrintingPrint update(Map args = [:]) {
        if (args.failOnError == null) args.failOnError = false

        TPrintingPrint obj = get(args.id)
        obj.properties = args

        obj.save(flush: true, failOnError: args.failOnError)
        return obj
    }

    @Transactional
    void delete(Serializable id) {
        TPrintingPrint obj = get(id)
        FileUtils.deleteFile(printQueueDirectory + obj.filename)
        obj.delete(flush: true)
    }

    @Transactional
    void emptyPrintQueue(Serializable printerId) {
        def prints = list(printer: printerId)
        for (print in prints) {
            delete(print.id)
        }
    }

}
