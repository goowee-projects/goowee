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
package goowee.printing

import goowee.commons.document.DocumentGenerator
import goowee.commons.document.DocumentGeneratorData
import goowee.elements.ElementsException
import goowee.tenant.TenantService
import groovy.transform.CompileStatic

import java.nio.file.Files

/**
 * Generates DOCX and PDF documents from templates stored for the current tenant.
 * Template rendering and document metadata are handled by {@link DocumentGenerator}.
 */
@CompileStatic
class DocumentGeneratorService {

    TenantService tenantService

    /**
     * Lists the available DOCX templates for the current tenant.
     *
     * @return template names without the {@code .docx} extension; an empty list if the template directory is missing
     */
    List<String> listAvailableTemplates() {
        File[] files = getTemplatesDirectory().listFiles()
        if (files == null) {
            return []
        }

        List<String> templates = new ArrayList<String>()
        for (File file in files) {
            if (file.isFile() && file.name.endsWith('.docx')) {
                templates.add(file.name.substring(0, file.name.length() - 5))
            }
        }
        return templates
    }

    /**
     * Generates a document and writes it to the supplied stream. The stream remains open after this method returns.
     * A localized template named {@code <templateName>_<language>.docx} is selected when present; otherwise the base
     * template is used.
     *
     * @param output destination stream for the generated document
     * @param data document fields, tables, images, format, and metadata
     * @param templateName template name without the {@code .docx} extension
     * @param language language suffix to use for a localized template, or {@code en} for the base template
     * @throws ElementsException if the stream or selected template is invalid
     */
    void generateDocument(OutputStream output, DocumentGeneratorData data, String templateName, String language) {
        if (output == null) {
            throw new ElementsException('documentGenerator.error.outputRequired')
        }

        File templateFile = resolveTemplateFile(templateName, language)
        String extension = data?.pdf ? '.pdf' : '.docx'
        File generatedFile = File.createTempFile('document-', extension)
        try {
            DocumentGenerator.generateDocument(templateFile, data, generatedFile)
            Files.copy(generatedFile.toPath(), output)
            output.flush()
        } finally {
            Files.deleteIfExists(generatedFile.toPath())
        }
    }

    /**
     * Generates a document at the specified output path. The file extension must match the format selected in
     * {@code data}.
     *
     * @param outputFilename destination path for the generated document
     * @param data document fields, tables, images, format, and metadata
     * @param templateName template name without the {@code .docx} extension
     * @param language language suffix to use for a localized template, or {@code en} for the base template
     * @throws ElementsException if the selected template is unavailable
     */
    void generateDocument(String outputFilename, DocumentGeneratorData data, String templateName, String language) {
        File templateFile = resolveTemplateFile(templateName, language)
        DocumentGenerator.generateDocument(templateFile, data, new File(outputFilename))
    }

    private File resolveTemplateFile(String templateName, String language) {
        List<String> availableTemplates = listAvailableTemplates()
        if (!availableTemplates.contains(templateName)) {
            throw new ElementsException('documentGenerator.error.templateUnavailable')
        }

        String resolvedTemplateName = templateName
        if (language && language != 'en') {
            String localizedTemplateName = "${templateName}_${language}"
            if (availableTemplates.contains(localizedTemplateName)) {
                resolvedTemplateName = localizedTemplateName
            }
        }
        return new File(getTemplatesDirectory(), "${resolvedTemplateName}.docx")
    }

    private File getTemplatesDirectory() {
        return new File(tenantService.currentTenantPrivateDir, 'document/templates')
    }
}
