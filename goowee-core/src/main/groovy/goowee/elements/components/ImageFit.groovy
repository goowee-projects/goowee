/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to you under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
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
 * Controls the sizing axis and crop alignment when an {@link Image} preserves its aspect ratio.
 */
@CompileStatic
enum ImageFit {

    /** The image fills the field width and determines its own height. */
    WIDTH_FULL,

    /** The image fills the field width and aligns any vertical crop to the top. */
    WIDTH_TOP,

    /** The image fills the field width and centers any vertical crop. */
    WIDTH_MIDDLE,

    /** The image fills the field width and aligns any vertical crop to the bottom. */
    WIDTH_BOTTOM,

    /** The image fills the field height and aligns any horizontal crop to the left. */
    HEIGHT_LEFT,

    /** The image fills the field height and centers any horizontal crop. */
    HEIGHT_CENTER,

    /** The image fills the field height and aligns any horizontal crop to the right. */
    HEIGHT_RIGHT
}
