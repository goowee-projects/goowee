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
package goowee.commons.utils

import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import org.apache.poi.ss.usermodel.*
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.streaming.SXSSFRow
import org.apache.poi.xssf.streaming.SXSSFSheet
import org.apache.poi.xssf.streaming.SXSSFWorkbook

import java.time.LocalDate
import java.time.LocalDateTime

@Slf4j
@CompileStatic
class ExportUtils {

    static void toCsv(String filename, List recordset, List<String> columns = [], Map exportProperties = [:], Closure exporter = {}) {
        log.info "EXPORTING FILE '${filename}'"
        toCsv(outputStreamFromFilename(filename), recordset, columns, exportProperties, exporter)
    }

    static void toCsv(OutputStream os, List recordset, List<String> columns = [], Map exportProperties = [:], Closure exporter = {}) {
        String delimiter = exportProperties.delimiter == null ? CSVFormat.DEFAULT.delimiterString : exportProperties.delimiter as String
        Character quote
        if (!exportProperties.containsKey('quote')) {
            quote = CSVFormat.DEFAULT.quoteCharacter
        } else if (!exportProperties.quote) {
            quote = null
        } else {
            quote = exportProperties.quote as Character
        }

        log.info "Writing CSV with delimiter: '${delimiter}', quote: '${quote}'"
        CSVFormat csvFormat = CSVFormat.Builder
                .create()
                .setDelimiter(delimiter)
                .setQuote(quote)
                .setRecordSeparator("\r\n")
                .setIgnoreEmptyLines(true)
                .get()

        PrintWriter writer = new PrintWriter(os)
        CSVPrinter printer = new CSVPrinter(writer, csvFormat)

        printer.printRecord(columns)
        for (record in recordset) {
            if (exporter) {
                Map normalizedRow
                if (record in Map) {
                    normalizedRow = record as Map
                } else {
                    normalizedRow = [:]
                    normalizedRow.id = ObjectUtils.getValue(record, 'id')
                    for (column in columns) {
                        normalizedRow[column] = ObjectUtils.getValue(record, column)
                    }
                }
                exporter.call(normalizedRow)
                record = normalizedRow
            }

            for (column in columns) {
                Object value = record[column]
                printer.print(value)
            }
            printer.println()

        }

        writer.flush()
        writer.close()
    }

    static void toExcel(String filename, List recordset, List<String> columns = [], Map exportProperties = [:], Closure exporter = {}) {
        log.info "EXPORTING FILE '${filename}'"
        toExcel(outputStreamFromFilename(filename), recordset, columns, exportProperties, exporter)
    }

    static void toExcel(OutputStream os, List recordset, List<String> columns = [], Map exportProperties = [:], Closure exporter = {}) {
        String sheetName = exportProperties.sheetName ?: 'Export'
        Map labels = exportProperties.labels as Map ?: [:]

        SXSSFWorkbook workbook = new SXSSFWorkbook()
        SXSSFSheet sheet = workbook.createSheet(sheetName)

        // Styles
        CreationHelper creationHelper = workbook.getCreationHelper()
        String dateTimeFormat = exportProperties.dateTimeFormat ?: 'yyyy-MM-dd H:mm:ss'
        CellStyle dateTimeCell = workbook.createCellStyle()
        short dateTimeStyle = creationHelper.createDataFormat().getFormat(dateTimeFormat)
        dateTimeCell.setAlignment(HorizontalAlignment.CENTER)
        dateTimeCell.setDataFormat(dateTimeStyle)

        String dateFormat = exportProperties.dateFormat ?: 'yyyy-MM-dd'
        CellStyle dateCell = workbook.createCellStyle()
        short dateStyle = creationHelper.createDataFormat().getFormat(dateFormat)
        dateCell.setAlignment(HorizontalAlignment.CENTER)
        dateCell.setDataFormat(dateStyle)

        CellStyle numberCell = workbook.createCellStyle()
        numberCell.setAlignment(HorizontalAlignment.CENTER)

        CellStyle booleanCell = workbook.createCellStyle()
        booleanCell.setAlignment(HorizontalAlignment.CENTER)


        // Auto get columns
        if (recordset && !columns) {
            columns = recordset[0].collect { it['key'] } as List<String>
        }

        // Frozen header & filters
        sheet.createFreezePane(0, 1)
        def lastCol = columns.size() - 1
        CellRangeAddress filterRange = new CellRangeAddress(0, 0, 0, lastCol)
        sheet.setAutoFilter(filterRange)

        // Background color
        CellStyle headerStyle = workbook.createCellStyle()
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.index)
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND)
        headerStyle.setAlignment(HorizontalAlignment.CENTER)
        Font font = workbook.createFont()
        font.setBold(true)
        headerStyle.setFont(font)
        Row headerRow = sheet.createRow(0)

        Integer col = 0
        for (column in columns) {
            String label = labels[column] == null ? column : labels[column]
            Cell c = headerRow.createCell(col)
            c.setCellValue(label)
            c.setCellStyle(headerStyle)
            col++
        }

        // Data
        //
        Integer row = 1
        for (record in recordset) {
            SXSSFRow sheetRow = sheet.createRow(row)

            if (exporter) {
                Map normalizedRow
                if (record in Map) {
                    normalizedRow = record as Map
                } else {
                    normalizedRow = [:]
                    normalizedRow.id = ObjectUtils.getValue(record, 'id')
                    for (column in columns) {
                        normalizedRow[column] = ObjectUtils.getValue(record, column)
                    }
                }
                exporter.call(normalizedRow)
                record = normalizedRow
            }

            col = 0
            for (column in columns) {
                Cell c = sheetRow.createCell(col)

                Object value = record[column]
                if (value) {
                    switch (value.getClass()) {
                        case LocalDateTime:
                            c.setCellValue(value as LocalDateTime)
                            c.setCellStyle(dateTimeCell)
                            break

                        case LocalDate:
                            c.setCellValue(value as LocalDate)
                            c.setCellStyle(dateCell)
                            break

                        case Date:
                            c.setCellValue(value as Date)
                            c.setCellStyle(dateCell)
                            break

                        case Boolean:
                            c.setCellValue(value as Boolean)
                            c.setCellStyle(booleanCell)
                            break

                        case Number:
                            c.setCellStyle(numberCell)
                            c.setCellValue(value as Double)
                            break

                        default:
                            c.setCellValue(value as String)
                    }
                }
                col++
            }
            row++
        }

        workbook.write(os)
        os.flush()
        os.close()
    }

    private static FileOutputStream outputStreamFromFilename(String filename) {
        File file = new File(filename)
        return new FileOutputStream(file)
    }
}
