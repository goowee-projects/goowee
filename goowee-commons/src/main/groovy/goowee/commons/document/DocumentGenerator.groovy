/*
 * Copyright 2021 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.commons.document

import fr.opensagres.poi.xwpf.converter.pdf.PdfConverter
import fr.opensagres.poi.xwpf.converter.pdf.PdfOptions
import fr.opensagres.xdocreport.document.IXDocReport
import fr.opensagres.xdocreport.document.images.ByteArrayImageProvider
import fr.opensagres.xdocreport.document.registry.XDocReportRegistry
import fr.opensagres.xdocreport.template.IContext
import fr.opensagres.xdocreport.template.TemplateEngineKind
import fr.opensagres.xdocreport.template.formatter.FieldsMetadata
import fr.opensagres.xdocreport.template.freemarker.FreemarkerTemplateEngine
import groovy.transform.CompileStatic
import org.apache.commons.text.StringEscapeUtils
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDDocumentInformation
import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.PackageProperties
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFRun
import org.apache.poi.xwpf.usermodel.XWPFPicture
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.apache.poi.xwpf.usermodel.XWPFTableCell
import org.apache.poi.xwpf.usermodel.XWPFTableRow
import org.apache.xmlbeans.impl.xb.xmlschema.SpaceAttribute
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBookmark
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDrawing
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTMarkupRange
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType

import java.nio.file.Files
import java.nio.file.Path

/**
 * Builds documents from DOCX templates using FreeMarker fields, repeating tables and images.
 * The generated result can be written as DOCX, PDF or both formats.
 *
 * @author Gianluca Sartori
 */
@CompileStatic
class DocumentGenerator {

    private DocumentGenerator() {
    }

    /**
     * Creates DOCX and PDF versions of a template, filling its scalar placeholders from {@code fields}.
     * Each non-null value is converted with {@link Object#toString()} before insertion.
     *
     * @param templateFile existing DOCX template containing the placeholders
     * @param fields placeholder names and values; neither keys nor values may be null
     * @param wordFile destination for the generated DOCX file
     * @param pdfFile destination for the generated PDF file
     * @throws IllegalArgumentException if an input is invalid, an output directory is missing, an extension is
     *                                  incorrect, or either output path refers to the template or the other output
     */
    static void generateWordAndPdf(File templateFile, Map<String, ?> fields, File wordFile, File pdfFile) {
        DocumentGeneratorData documentData = new DocumentGeneratorData()
        documentData.setFields(toStringFields(fields))
        generateWordAndPdf(templateFile, documentData, wordFile, pdfFile)
    }

    /**
     * Produces both supported formats using all values in {@code documentData}, including fields, tables, images
     * and metadata.
     *
     * @param templateFile existing DOCX template to populate
     * @param documentData values and metadata to apply to the generated document
     * @param wordFile path for the DOCX result; its parent directory must already exist
     * @param pdfFile path for the PDF result; its parent directory must already exist
     * @throws IllegalArgumentException if the template or data is invalid, an extension is wrong, a parent directory
     *                                  is missing, or an output path matches the template or the other output path
     */
    static void generateWordAndPdf(File templateFile, DocumentGeneratorData documentData, File wordFile, File pdfFile) {
        validateTemplate(templateFile)
        validateData(documentData)
        validateOutput(wordFile, '.docx', templateFile)
        validateOutput(pdfFile, '.pdf', templateFile)
        validateDifferentOutputs(wordFile, pdfFile)

        ByteArrayOutputStream renderedDocx = renderDocx(templateFile, documentData)
        ByteArrayOutputStream finalDocx = addDocxMetadata(renderedDocx, documentData)
        writeDocx(finalDocx, wordFile)
        renderPdf(finalDocx, documentData, pdfFile)
    }

    /**
     * Generates one file in the format selected by {@code documentData.pdf}: PDF when true, DOCX when false.
     * Metadata supplied in {@code documentData} is written to the selected format where supported.
     *
     * @param templateFile existing DOCX template to populate
     * @param documentData values, output-format selection and optional document metadata
     * @param outputFile destination path; the extension must match the selected format and its parent must exist
     * @throws IllegalArgumentException if the template or data is invalid, the extension does not match the format,
     *                                  the output directory is missing, or the output path refers to the template
     */
    static void generateDocument(File templateFile, DocumentGeneratorData documentData, File outputFile) {
        validateTemplate(templateFile)
        validateData(documentData)
        validateOutput(outputFile, documentData.pdf ? '.pdf' : '.docx', templateFile)
        ByteArrayOutputStream renderedDocx = renderDocx(templateFile, documentData)
        if (documentData.pdf) {
            renderPdf(renderedDocx, documentData, outputFile)
        } else {
            writeDocx(addDocxMetadata(renderedDocx, documentData), outputFile)
        }
    }

    private static ByteArrayOutputStream renderDocx(File templateFile, DocumentGeneratorData documentData) {
        ByteArrayOutputStream processedTemplate = processTemplateFile(templateFile)
        ByteArrayInputStream templateInput = new ByteArrayInputStream(processedTemplate.toByteArray())
        IXDocReport report
        try {
            report = XDocReportRegistry.getRegistry().loadReport(templateInput, TemplateEngineKind.Freemarker)
        } finally {
            templateInput.close()
        }
        FieldsMetadata metadata = report.createFieldsMetadata()
        IContext context = report.createContext()

        addScalarFields(context, documentData.fields)
        addTables(context, metadata, documentData.tables)
        addImages(context, metadata, documentData.images)

        report.setTemplateEngine(new FreemarkerTemplateEngine())
        report.setFieldsMetadata(metadata)

        ByteArrayOutputStream renderedDocx = new ByteArrayOutputStream()
        report.process(context, renderedDocx)

        return renderedDocx
    }

    private static void addScalarFields(IContext context, Map<String, String> fields) {
        for (Map.Entry<String, String> field in fields.entrySet()) {
            context.put(field.key, StringEscapeUtils.escapeXml10(field.value))
        }
    }

    private static void addTables(IContext context, FieldsMetadata metadata, Map<String, List<Map<String, String>>> tables) {
        for (Map.Entry<String, List<Map<String, String>>> table in tables.entrySet()) {
            if (!table.value) {
                continue
            }

            List<Map<String, String>> escapedRows = new ArrayList<Map<String, String>>()
            for (Map<String, String> row in table.value) {
                Map<String, String> escapedRow = new LinkedHashMap<String, String>()
                for (Map.Entry<String, String> field in row.entrySet()) {
                    escapedRow.put(field.key, StringEscapeUtils.escapeXml10(field.value))
                    metadata.addFieldAsList("${table.key}.${field.key}")
                }
                escapedRows.add(escapedRow)
            }

            context.put(table.key, escapedRows)
        }
    }

    private static void addImages(IContext context, FieldsMetadata metadata, Map<String, DocumentGeneratorImage> images) {
        for (Map.Entry<String, DocumentGeneratorImage> image in images.entrySet()) {
            metadata.addFieldAsImage(image.key)
            context.put(image.key, getImageProvider(image.value))
        }
    }

    private static ByteArrayOutputStream processTemplateFile(File inputFile) {
        InputStream input = new FileInputStream(inputFile)
        XWPFDocument document = new XWPFDocument(input)
        try {
            Integer imageNumber = 0
            for (XWPFParagraph paragraph in document.getParagraphs()) {
                mergeFreemarkerRuns(paragraph, false)
                imageNumber = addBookmarkToImages(paragraph, imageNumber)
            }

            for (XWPFTable table in document.getTables()) {
                for (XWPFTableRow row in table.getRows()) {
                    for (XWPFTableCell cell in row.getTableCells()) {
                        for (XWPFParagraph paragraph in cell.getParagraphs()) {
                            mergeFreemarkerRuns(paragraph, true)
                            imageNumber = addBookmarkToImages(paragraph, imageNumber)
                        }
                    }
                }
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream()
            document.write(output)
            return output
        } finally {
            document.close()
            input.close()
        }
    }

    private static ByteArrayOutputStream setDocxMetadata(ByteArrayOutputStream input, DocumentGeneratorData data) {
        ByteArrayOutputStream output = new ByteArrayOutputStream()
        ByteArrayInputStream source = new ByteArrayInputStream(input.toByteArray())
        XWPFDocument document = new XWPFDocument(source)
        try {
            OPCPackage pkg = document.getPackage()
            PackageProperties props = pkg.getPackageProperties()

            if (data.title) {
                props.setTitleProperty(data.title)
            }

            if (data.creator) {
                props.setCreatorProperty(data.creator)
            }

            if (data.description) {
                props.setDescriptionProperty(data.description)
            }

            if (data.subject) {
                props.setSubjectProperty(data.subject)
            }

            if (data.keywords) {
                props.setKeywordsProperty(data.keywords)
            }

            if (data.category) {
                props.setCategoryProperty(data.category)
            }

            if (data.contentStatus) {
                props.setContentStatusProperty(data.contentStatus)
            }

            if (data.revision) {
                props.setRevisionProperty(data.revision)
            }

            document.write(output)
            return output
        } finally {
            document.close()
            source.close()
        }
    }

    private static void renderPdf(ByteArrayOutputStream docx, DocumentGeneratorData data, File outputFile) {
        ByteArrayInputStream input = new ByteArrayInputStream(docx.toByteArray())
        XWPFDocument document = new XWPFDocument(input)
        ByteArrayOutputStream pdf = new ByteArrayOutputStream()
        try {
            PdfConverter.getInstance().convert(document, pdf, PdfOptions.create())
        } finally {
            document.close()
            input.close()
        }

        OutputStream output = new FileOutputStream(outputFile)
        try {
            if (data.hasMetadata) {
                setPdfMetadata(pdf, data, output)
            } else {
                pdf.writeTo(output)
            }
        } finally {
            output.close()
        }
    }

    private static void setPdfMetadata(ByteArrayOutputStream input, DocumentGeneratorData data, OutputStream output) {
        PDDocument document = PDDocument.load(input.toByteArray())
        try {
            PDDocumentInformation info = document.getDocumentInformation()

            if (data.title) {
                info.setTitle(data.title)
            }

            if (data.creator) {
                info.setCreator(data.creator)
            }

            if (data.description) {
                info.setCustomMetadataValue('Description', data.description)
            }

            if (data.subject) {
                info.setSubject(data.subject)
            }

            if (data.keywords) {
                info.setKeywords(data.keywords)
            }

            if (data.category) {
                info.setCustomMetadataValue('Category', data.category)
            }

            if (data.contentStatus) {
                info.setCustomMetadataValue('ContentStatus', data.contentStatus)
            }

            if (data.revision) {
                info.setCustomMetadataValue('Revision', data.revision)
            }

            document.save(output)
        } finally {
            document.close()
        }
    }

    private static Map<String, String> toStringFields(Map<String, ?> fields) {
        if (fields == null) {
            throw new IllegalArgumentException('Document fields must not be null')
        }

        Map<String, String> result = new LinkedHashMap<String, String>()
        for (Map.Entry<String, ?> field in fields.entrySet()) {
            if (field.key == null || field.value == null) {
                throw new IllegalArgumentException('Document field names and values must not be null')
            }

            result.put(field.key, field.value.toString())
        }
        return result
    }

    private static ByteArrayImageProvider getImageProvider(DocumentGeneratorImage image) {
        ByteArrayImageProvider provider = new ByteArrayImageProvider(image.imageBytes)
        if (image.width && image.height) {
            provider.setSize(image.width, image.height)
        }

        return provider
    }

    private static void mergeFreemarkerRuns(XWPFParagraph paragraph, Boolean mergeField) {
        List<XWPFRun> runs = paragraph.getRuns()
        StringBuilder merged = new StringBuilder()
        int start = -1

        for (int i = 0; i < runs.size(); i++) {
            String text = runs.get(i).text()
            if (text == null) {
                continue
            }

            merged.append(text)
            if (text.contains('${') || text.contains('[#') || start >= 0) {
                if (start == -1) {
                    start = i
                }

                if (text.contains('}') || text.contains('/#')) {
                    String placeholder = merged.toString().trim()
                    XWPFRun sourceRun = runs.get(start)
                    for (int j = start; j <= i; j++) {
                        runs.get(j).setText('', 0)
                    }

                    if (mergeField) {
                        insertMergeField(paragraph, start, placeholder, sourceRun)
                        break
                    }

                    runs.get(start).setText(placeholder, 0)
                    merged.setLength(0)
                    start = -1
                }
            }
        }
    }

    private static void insertMergeField(XWPFParagraph paragraph, int position, String fieldName, XWPFRun sourceRun) {
        XWPFRun runBegin = paragraph.insertNewRun(position++)
        copyStyle(sourceRun, runBegin)
        runBegin.getCTR().addNewFldChar().setFldCharType(STFldCharType.BEGIN)

        XWPFRun runInstruction = paragraph.insertNewRun(position++)
        copyStyle(sourceRun, runInstruction)
        CTR instruction = runInstruction.getCTR()
        instruction.addNewInstrText().setStringValue(' MERGEFIELD ' + fieldName + ' ')
        instruction.getInstrTextArray(0).setSpace(SpaceAttribute.Space.PRESERVE)

        XWPFRun runSeparator = paragraph.insertNewRun(position++)
        copyStyle(sourceRun, runSeparator)
        runSeparator.getCTR().addNewFldChar().setFldCharType(STFldCharType.SEPARATE)

        XWPFRun runText = paragraph.insertNewRun(position++)
        copyStyle(sourceRun, runText)
        runText.setText(fieldName)

        XWPFRun runEnd = paragraph.insertNewRun(position)
        copyStyle(sourceRun, runEnd)
        runEnd.getCTR().addNewFldChar().setFldCharType(STFldCharType.END)
    }

    private static void copyStyle(XWPFRun source, XWPFRun target) {
        target.setBold(source.isBold())
        target.setItalic(source.isItalic())
        target.setStrikeThrough(source.isStrikeThrough())
        target.setUnderline(source.getUnderline())
        target.setColor(source.getColor())
        target.setFontFamily(source.getFontFamily())
        Double fontSize = source.getFontSizeAsDouble()
        if (fontSize) {
            target.setFontSize(fontSize.intValue())
        }

        target.setTextPosition(source.getTextPosition())
    }

    private static Integer addBookmarkToImages(XWPFParagraph paragraph, Integer imageNumber) {
        List<XWPFRun> runs = paragraph.getRuns()
        for (int i = 0; i < runs.size(); i++) {
            XWPFRun run = runs.get(i)
            List<XWPFPicture> pictures = run.getEmbeddedPictures()
            if (pictures.isEmpty()) {
                continue
            }

            imageNumber++
            CTP ctp = paragraph.getCTP()
            CTBookmark bookmarkStart = ctp.insertNewBookmarkStart(0)
            bookmarkStart.setId(imageNumber.toBigInteger())
            bookmarkStart.setName("image${imageNumber}")

            XWPFRun runTo = paragraph.createRun()
            CTR ctrFrom = run.getCTR()
            CTR ctrTo = runTo.getCTR()
            CTDrawing drawing = (CTDrawing) ctrFrom.getDrawingArray(0).copy()
            ctrFrom.removeDrawing(0)
            ctrTo.addNewDrawing().set(drawing)

            CTMarkupRange bookmarkEnd = ctp.insertNewBookmarkEnd(0)
            bookmarkEnd.setId(imageNumber.toBigInteger())
        }
        return imageNumber
    }

    private static void validateTemplate(File templateFile) {
        if (templateFile == null || !templateFile.isFile()) {
            throw new IllegalArgumentException('The DOCX template file must exist')
        }

        if (!templateFile.name.toLowerCase(Locale.ROOT).endsWith('.docx')) {
            throw new IllegalArgumentException('The template file must have a .docx extension')
        }
    }

    private static void validateData(DocumentGeneratorData data) {
        if (data == null) {
            throw new IllegalArgumentException('Document data must not be null')
        }
    }

    private static void validateOutput(File outputFile, String extension, File templateFile) {
        if (outputFile == null || !outputFile.name.toLowerCase(Locale.ROOT).endsWith(extension)) {
            throw new IllegalArgumentException("The output file must have a ${extension} extension")
        }

        if (outputFile.toPath().toAbsolutePath().normalize() == templateFile.toPath().toAbsolutePath().normalize()) {
            throw new IllegalArgumentException('Output file must be different from the template file')
        }

        Path parent = outputFile.toPath().toAbsolutePath().normalize().parent
        if (parent == null || !Files.isDirectory(parent)) {
            throw new IllegalArgumentException('The output directory must exist')
        }
    }

    private static void validateDifferentOutputs(File firstOutput, File secondOutput) {
        Path firstPath = firstOutput.toPath().toAbsolutePath().normalize()
        Path secondPath = secondOutput.toPath().toAbsolutePath().normalize()
        if (firstPath == secondPath) {
            throw new IllegalArgumentException('Word and PDF output files must be different')
        }
    }

    private static ByteArrayOutputStream addDocxMetadata(ByteArrayOutputStream docx, DocumentGeneratorData data) {
        if (data.hasMetadata) {
            return setDocxMetadata(docx, data)
        }

        return docx
    }

    private static void writeDocx(ByteArrayOutputStream docx, File outputFile) {
        Files.write(outputFile.toPath(), docx.toByteArray())
    }
}
