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
import org.apache.commons.csv.CSVRecord
import org.apache.commons.lang3.time.StopWatch
import org.apache.poi.ss.usermodel.*

/**
 * Created by sartori on 29/08/16.
 */

@Slf4j
@CompileStatic
class ImportUtils {

    static void fromCsv(String filename, List<String> columns, Map importProperties = [:], Closure importer) {
        log.info "IMPORTING FILE '${filename}'"
        fromCsv(inputStreamFromFilename(filename), columns, importProperties, importer)
    }

    static List<String> columnsFromCsv(String filename, Map importProperties = [:]) {
        initializeCsvImportProperties(importProperties)
        String delimiter = importProperties.delimiter as String
        Character quote = importProperties.quote as Character

        InputStream is = inputStreamFromFilename(filename)
        Reader reader = new InputStreamReader(is)
        CSVFormat csvFormat = CSVFormat.Builder
                .create()
                .setDelimiter(delimiter)
                .setQuote(quote)
                .setRecordSeparator("\r\n")
                .setIgnoreEmptyLines(true)
                .get()

        List<String> columns = []
        Iterable<CSVRecord> records = csvFormat.parse(reader)
        CSVRecord record = records.iterator().next()
        columns.addAll(record.toList())

        is.close()
        return columns
    }

    static void fromCsv(String filename, Map importProperties = [:], Closure importer) {
        List<String> columns = columnsFromCsv(filename, importProperties)
        fromCsv(filename, columns, importProperties, importer)
    }

    static void fromCsv(InputStream is, List<String> columns, Map importProperties = [:], Closure importer) {
        initializeCsvImportProperties(importProperties)
        Integer startAt = importProperties.startAt as Integer
        Integer stopAt = importProperties.stopAt as Integer
        String delimiter = importProperties.delimiter
        Character quote = importProperties.quote as Character

        log.info "Reading CSV with delimiter: '${delimiter}', quote: '${quote}', starting at line: '${startAt}'"

        Reader reader = new InputStreamReader(is)
        CSVFormat csvFormat = CSVFormat.Builder
                .create()
                .setDelimiter(delimiter)
                .setQuote(quote)
                .setRecordSeparator("\r\n")
                .setIgnoreEmptyLines(true)
                .get()

        StopWatch sw = new StopWatch()
        sw.start()

        Integer line = 1
        Integer success = 0
        Integer error = 0
        Iterable<CSVRecord> records = csvFormat.parse(reader)
        for (record in records) {
            if (line < startAt) {
                line++
                continue
            }

            Map rowToImport = [:]
            Integer colPosition = 0
            for (column in columns) {
                if (colPosition > record.size() - 1) {
                    log.error "Expecting ${columns.size()} columns but row contains ${record.size()} columns"
                    continue
                }

                rowToImport[column] = record.get(colPosition)
                colPosition++
            }

            log.trace "PROCESSING ROW: $rowToImport"
            try {
                importer.call(rowToImport)
                success++
            } catch (e) {
                logError(line, rowToImport, importProperties, e)
                error++
            }

            line++

            if (stopAt > 0 && line > stopAt) {
                break
            }
        }

        is.close()
        sw.stop()
        log.info "IMPORTED $line ROWS IN ${sw.toString()} (SUCCESS: ${success}, ERROR: ${error}"
    }

    private static void initializeCsvImportProperties(Map importProperties) {
        importProperties.startAt = importProperties.startAt ?: 2
        importProperties.stopAt = importProperties.stopAt ?: 0
        importProperties.delimiter = importProperties.delimiter == null ? CSVFormat.DEFAULT.delimiterString : importProperties.delimiter
        if (!importProperties.containsKey('quote')) {
            importProperties.quote = CSVFormat.DEFAULT.quoteCharacter
        } else if (!importProperties.quote) {
            importProperties.quote = null
        } else {
            importProperties.quote = importProperties.quote as Character
        }
    }

    static void fromExcel(String filename, List<String> columns, Map importProperties = [:], Closure importer) {
        log.info "IMPORTING FILE '${filename}'"
        fromExcel(inputStreamFromFilename(filename), columns, importProperties, importer)
    }

    static void fromExcel(InputStream is, List<String> columns, Map importProperties = [:], Closure importer) {
        String sheetName = importProperties.sheetName ?: ''
        Integer startAt = importProperties.startAt as Integer ?: 2
        Integer stopAt = importProperties.stopAt as Integer ?: 0
        List booleanColumns = importProperties.booleanColumns as List ?: []
        List trueValues = importProperties.trueValues as List ?: ['true']
        List falseValues = importProperties.falseValues as List ?: ['false']

        StopWatch sw = new StopWatch()
        sw.start()

        Workbook wb
        wb = WorkbookFactory.create(is)

        Sheet sheet
        // If not specified we get the first sheet
        if (sheetName) {
            sheet = wb.getSheet(sheetName)
        } else {
            sheet = wb.getSheetAt(0)
        }

        Integer line = 1
        Integer success = 0
        Integer error = 0
        for (Row row in sheet) {
            def rowToImport = [:]
            for (Cell cell in row) {
                if (line >= startAt) {
                    def field = columns[cell.columnIndex]
                    if (field) {
                        Object value
                        CellType type = cell.cellType
                        switch (type) {
                            case CellType.BOOLEAN:
                                value = cell.booleanCellValue
                                break

                            case CellType.NUMERIC:
                                value = cell.numericCellValue
                                break

                            case [CellType.STRING, CellType.BLANK]:
                                value = cell.stringCellValue
                                break

                            default:
                                log.error "CANNOT DETERMINE VALUE TYPE AT LINE $line FROM FIELD '$field', RETURNING null"
                                value = null
                        }

                        if (field in booleanColumns && value in trueValues) {
                            rowToImport[field] = true

                        } else if (field in booleanColumns && value in falseValues) {
                            rowToImport[field] = false

                        } else {
                            rowToImport[field] = value
                        }
                    }
                }
            }

            if (line >= startAt) {
                log.trace "PROCESSING ROW: $rowToImport"
                try {
                    importer.call(rowToImport)
                    success++
                } catch (e) {
                    logError(line, rowToImport, importProperties, e)
                    error++
                }
            }

            line++

            if (stopAt > 0 && line > stopAt) {
                break
            }
        }

        is.close()
        sw.stop()
        log.info "IMPORTED $line ROWS IN ${sw.toString()} (SUCCESS: ${success}, ERROR: ${error}"
    }

    static private logError(Integer line, Map rowToImport, Map importProperties, Exception e = null) {
        def errorMsg = "ERROR IMPORTING LINE: ${line}\n" +
                " - ROW: ${rowToImport}\n" +
                " - Properties: $importProperties\n"

        if (e) errorMsg += " - Exception: ${LogUtils.logStackTrace(e)}\n"

        errorMsg += "\n"

        log.error errorMsg
    }

    private static FileInputStream inputStreamFromFilename(String filename) {
        File file = new File(filename)
        return new FileInputStream(file)
    }

}
