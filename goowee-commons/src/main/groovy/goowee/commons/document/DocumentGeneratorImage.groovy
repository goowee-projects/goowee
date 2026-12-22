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

import groovy.transform.CompileStatic

/**
 * Stores image bytes and optional dimensions for an image field in a generated document.
 * @author Gianluca Sartori
 */
@CompileStatic
class DocumentGeneratorImage {

    /** Image field name used by the document template. */
    String name

    /** Encoded image content. */
    byte[] imageBytes

    /** Optional rendered width. */
    Integer width

    /** Optional rendered height. */
    Integer height

    /**
     * Creates an image value for a document template.
     *
     * @param name image field name used by the template
     * @param imageBytes encoded image data
     * @param width rendered width, or null to use the image's natural size
     * @param height rendered height, or null to use the image's natural size
     */
    DocumentGeneratorImage(String name, byte[] imageBytes, Integer width = null, Integer height = null) {
        this.name = name
        this.imageBytes = imageBytes
        this.width = width
        this.height = height
    }

    /**
     * Sets the dimensions used to render the image.
     *
     * @param width rendered width
     * @param height rendered height
     */
    void setSize(Integer width, Integer height) {
        this.width = width
        this.height = height
    }
}
