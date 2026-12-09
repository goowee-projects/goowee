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
package goowee.elements.components

import groovy.transform.CompileStatic

/**
 * Controls vertical alignment when an {@link Image} fills the available width.
 */
@CompileStatic
enum ImageFitWidth {

    /** The image determines its height and the configured field rows are ignored. */
    FULL,

    /** The field keeps its configured height and clips the image from the bottom. */
    TOP,

    /** The field keeps its configured height and clips the image equally at both ends. */
    MIDDLE,

    /** The field keeps its configured height and clips the image from the top. */
    BOTTOM
}
