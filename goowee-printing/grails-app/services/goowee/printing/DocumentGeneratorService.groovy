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
 * Selects document templates from the current tenant's private directory and delegates rendering to
 * {@link DocumentGenerator}.
 */
@CompileStatic
class DocumentGeneratorService {

    TenantService tenantService

    /**
     * Finds the DOCX templates available to the current tenant.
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
            String filename = file.name
            if (file.isFile() && filename.endsWith('.docx')) {
                templates.add(filename.substring(0, filename.length() - '.docx'.length()))
            }
        }

        return templates
    }

    /**
     * Renders the selected template to a temporary file, copies the result to {@code output} and flushes the stream.
     * When a localized {@code <templateName>_<language>.docx} exists, it is used in place of the base template.
     *
     * @param output destination stream; it remains open after this method returns
     * @param data values, format choice and optional metadata for the document
     * @param templateName available template name without its {@code .docx} suffix
     * @param language suffix used to look for a localized template; {@code en} selects the base template
     * @throws ElementsException if {@code output} is null or the requested template is unavailable
     * @throws IllegalArgumentException if the document data or selected output path is invalid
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
     * Renders a document directly to the given path. The output suffix must agree with the format selected in
     * {@code data}; localized templates are preferred when available for {@code language}.
     *
     * @param outputFilename destination path for the generated PDF or DOCX file
     * @param data values, format choice and optional metadata for the document
     * @param templateName available template name without its {@code .docx} suffix
     * @param language suffix used to look for a localized template; {@code en} selects the base template
     * @throws ElementsException if the requested template is unavailable
     * @throws IllegalArgumentException if the document data, output suffix or destination path is invalid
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
