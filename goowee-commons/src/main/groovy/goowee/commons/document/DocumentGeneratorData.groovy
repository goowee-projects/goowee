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

import goowee.commons.utils.BarcodeUtils
import goowee.commons.utils.image.ImageFormat
import goowee.commons.utils.image.ImageUtils
import groovy.transform.CompileStatic

import java.awt.image.BufferedImage

/**
 * Holds the fields, tables, images, format, and metadata used to render a document.
 * PDF output is enabled by default.
 * @author Gianluca Sartori
 */
@CompileStatic
class DocumentGeneratorData {

    protected Map<String, String> fields = [:]
    protected Map<String, List<Map<String, String>>> tables = [:]
    protected Map<String, DocumentGeneratorImage> images = [:]

    private Boolean hasMetadata = false

    /** Document title written to DOCX and PDF metadata. */
    String title

    /** Document creator written to DOCX and PDF metadata. */
    String creator

    /** Document description written to DOCX and PDF metadata. */
    String description

    /** Document subject written to DOCX and PDF metadata. */
    String subject

    /** Document keywords written to DOCX and PDF metadata. */
    String keywords

    /** Document category written to DOCX and PDF metadata. */
    String category

    /** Document content status written to DOCX and PDF metadata. */
    String contentStatus

    /** Document revision written to DOCX and PDF metadata. */
    String revision

    /** Selects PDF output when {@code true} and DOCX output when {@code false}. Defaults to {@code true}. */
    Boolean pdf = true

    /**
     * Replaces the document's scalar fields.
     *
     * @param fields field names and values to insert into the template
     * @throws IllegalArgumentException if the map or any key or value is null
     */
    void setFields(Map<String, String> fields) {
        verifyTypes(fields)
        this.fields = fields
    }

    /**
     * Adds or replaces a scalar template field.
     *
     * @param name field name used by the template
     * @param value value inserted into the template
     * @throws IllegalArgumentException if the value is null
     */
    void addField(String name, String value) {
        if (value == null) {
            throw new IllegalArgumentException("Field '${name}' must not be null")
        }

        fields[name] = value
    }

    /**
     * Adds a repeating table to the document.
     *
     * @param name table name used by the template
     * @param recordset non-null rows represented as maps of field names to values
     * @throws IllegalArgumentException if a row or any key or value is null
     */
    void addTable(String name, List<Map<String, String>> recordset) {
        tables[name] = []
        for (Map<String, String> record in recordset) {
            verifyTypes(record)
            tables[name].add(record)
        }
    }

    private static void verifyTypes(Map<String, String> values) {
        if (values == null) {
            throw new IllegalArgumentException('Document values must not be null')
        }

        for (Map.Entry<String, String> field in values.entrySet()) {
            if (field.key == null || field.value == null) {
                throw new IllegalArgumentException('Document field names and values must not be null')
            }
        }
    }

    /**
     * Adds a generated EAN-13 barcode image to the document.
     *
     * @param name image field name used by the template
     * @param code barcode data
     * @param width rendered width
     * @param height rendered height
     */
    void addImageEAN13(String name, String code, Integer width, Integer height) {
        addImage(name, BarcodeUtils.generateEAN13(code, width, height))
    }

    /**
     * Adds a generated UPC-A barcode image to the document.
     *
     * @param name image field name used by the template
     * @param code barcode data
     * @param width rendered width
     * @param height rendered height
     */
    void addImageUPCA(String name, String code, Integer width, Integer height) {
        addImage(name, BarcodeUtils.generateUPCA(code, width, height))
    }

    /**
     * Adds a generated Code 128 barcode image to the document.
     *
     * @param name image field name used by the template
     * @param code barcode data
     * @param width rendered width
     * @param height rendered height
     */
    void addImageCode128(String name, String code, Integer width, Integer height) {
        addImage(name, BarcodeUtils.generateCode128(code, width, height))
    }

    /**
     * Adds a generated ITF barcode image to the document.
     *
     * @param name image field name used by the template
     * @param code barcode data
     * @param width rendered width
     * @param height rendered height
     */
    void addImageITF(String name, String code, Integer width, Integer height) {
        addImage(name, BarcodeUtils.generateITF(code, width, height))
    }

    /**
     * Adds a generated Data Matrix barcode image to the document.
     *
     * @param name image field name used by the template
     * @param code barcode data
     * @param width rendered width
     * @param height rendered height
     */
    void addImageDataMatrix(String name, String code, Integer width, Integer height) {
        addImage(name, BarcodeUtils.generateDataMatrix(code, width, height))
    }

    /**
     * Adds a generated QR code image to the document.
     *
     * @param name image field name used by the template
     * @param code barcode data
     * @param width rendered width
     * @param height rendered height
     */
    void addImageQRCode(String name, String code, Integer width, Integer height) {
        addImage(name, BarcodeUtils.generateQRCode(code, width, height))
    }

    /**
     * Loads and scales an image to the requested width while preserving its aspect ratio.
     *
     * @param name image field name used by the template
     * @param imagePathname path to the image file
     * @param width rendered width
     */
    void addImageScaleWidth(String name, String imagePathname, Integer width) {
        addImage(name, ImageUtils.scaleWidth(ImageUtils.load(imagePathname), width), true)
    }

    /**
     * Loads and scales an image to the requested height while preserving its aspect ratio.
     *
     * @param name image field name used by the template
     * @param imagePathname path to the image file
     * @param height rendered height
     */
    void addImageScaleHeight(String name, String imagePathname, Integer height) {
        addImage(name, ImageUtils.scaleHeight(ImageUtils.load(imagePathname), height), true)
    }

    /**
     * Loads and resizes an image to the requested dimensions.
     *
     * @param name image field name used by the template
     * @param imagePathname path to the image file
     * @param width rendered width
     * @param height rendered height
     */
    void addImage(String name, String imagePathname, Integer width, Integer height) {
        addImage(name, ImageUtils.resize(ImageUtils.load(imagePathname), width, height), true)
    }

    /**
     * Loads an image from a file and adds it to the document.
     *
     * @param name image field name used by the template
     * @param imagePathname path to the image file
     * @param originalSize when true, uses the image's original dimensions
     */
    void addImage(String name, String imagePathname, Boolean originalSize = false) {
        addImage(name, ImageUtils.load(imagePathname), originalSize)
    }

    /**
     * Adds a buffered image to the document as PNG data.
     *
     * @param name image field name used by the template
     * @param image source image
     * @param originalSize when true, uses the image's original dimensions
     */
    void addImage(String name, BufferedImage image, Boolean originalSize = false) {
        DocumentGeneratorImage documentImage = new DocumentGeneratorImage(name, ImageUtils.toByteArray(image, ImageFormat.PNG))
        if (originalSize) {
            documentImage.setSize(image.width, image.height)
        }

        images[name] = documentImage
    }

    /**
     * Indicates whether any document metadata has been set.
     *
     * @return true when at least one metadata setter has been called
     */
    Boolean getHasMetadata() {
        return hasMetadata
    }

    /** Sets the document title and marks metadata as present. */
    void setTitle(String title) {
        this.title = title
        hasMetadata = true
    }

    /** Sets the document creator and marks metadata as present. */
    void setCreator(String creator) {
        this.creator = creator
        hasMetadata = true
    }

    /** Sets the document description and marks metadata as present. */
    void setDescription(String description) {
        this.description = description
        hasMetadata = true
    }

    /** Sets the document subject and marks metadata as present. */
    void setSubject(String subject) {
        this.subject = subject
        hasMetadata = true
    }

    /** Sets the document keywords and marks metadata as present. */
    void setKeywords(String keywords) {
        this.keywords = keywords
        hasMetadata = true
    }

    /** Sets the document category and marks metadata as present. */
    void setCategory(String category) {
        this.category = category
        hasMetadata = true
    }

    /** Sets the document content status and marks metadata as present. */
    void setContentStatus(String contentStatus) {
        this.contentStatus = contentStatus
        hasMetadata = true
    }

    /** Sets the document revision and marks metadata as present. */
    void setRevision(String revision) {
        this.revision = revision
        hasMetadata = true
    }
}
