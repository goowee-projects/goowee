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

import goowee.elements.core.Component
import groovy.transform.CompileStatic

/**
 * Displays an image from a browser-readable URL or path.
 * <p>
 * When {@code keepAspectRatio} is {@code true}, {@link ImageFitWidth#FULL} makes the image
 * use the full field width and determine its own height. The other {@link ImageFitWidth}
 * values keep the configured field height and crop the image using the selected
 * vertical alignment. If {@code fitWidth} is unset, the image fits within the field.
 * When added to a form, the field's {@code rows} setting controls its height unless
 * {@code fitWidth} is {@link ImageFitWidth#FULL}.
 * The {@code keepAspectRatio} property defaults to {@code true}; set it to {@code false}
 * to stretch the image to fill the field. When the aspect ratio is preserved and
 * {@code fitWidth} is unset, unused space is transparent unless a
 * {@code backgroundColor} is specified.
 * </p>
 * <p>
 * An optional {@code tag} can be positioned with {@link ImageTagPlacement}.
 * </p>
 *
 * @author Gianluca Sartori
 */

@CompileStatic
class Image extends Component {

    /** Browser-readable URL or path of the image to display. */
    String image

    /** Optional label displayed over the image. */
    String tag

    /** Background color of the optional image tag. */
    String tagBackgroundColor

    /** Text and border color of the optional image tag. */
    String tagTextColor

    /** Position of the tag relative to the image. Defaults to {@link ImageTagPlacement#BOTTOM_CENTER}. */
    ImageTagPlacement tagPlacement

    /** Whether the image preserves its aspect ratio. Defaults to {@code true}. */
    Boolean keepAspectRatio

    /** How the image fits the field width while preserving its aspect ratio. */
    ImageFitWidth fitWidth

    /** Inner spacing between the image and its edge, in rem. Defaults to {@code 0}. */
    Double padding

    /**
     * Creates an image component from the given arguments.
     *
     * @param args component arguments, including {@code image}, {@code keepAspectRatio},
     *             {@code fitWidth}, {@code padding}, {@code tag}, {@code tagBackgroundColor},
     *             {@code tagTextColor}, and {@code tagPlacement} ({@link ImageTagPlacement})
     */
    Image(Map args) {
        super(args)

        image = args.image
        tag = args.tag
        tagBackgroundColor = args.tagBackgroundColor
        tagTextColor = args.tagTextColor
        tagPlacement = args.tagPlacement == null
            ? ImageTagPlacement.BOTTOM_CENTER
            : (args.tagPlacement as ImageTagPlacement)

        Double argsPadding = args.padding as Double
        padding = (argsPadding == null || argsPadding < 0) ? 0d : argsPadding
        fitWidth = args.fitWidth as ImageFitWidth

        keepAspectRatio = args.keepAspectRatio == null ? true : args.keepAspectRatio as Boolean
        containerSpecs.multiline = !(keepAspectRatio && fitWidth == ImageFitWidth.FULL)
        containerSpecs.ignoreRows = keepAspectRatio && fitWidth == ImageFitWidth.FULL
        containerSpecs.respectSingleRow = keepAspectRatio && fitWidth != null && fitWidth != ImageFitWidth.FULL
    }

    String getCssStyle() {
        String result = cssStyleColors
        if (padding > 0) result += " padding: ${padding}rem;"
        return result
    }

    String getTagCssStyle() {
        String result = ''

        if (tagBackgroundColor) result += " background-color: ${tagBackgroundColor};"
        if (tagTextColor) result += " color: ${tagTextColor}; border-color: ${tagTextColor};"
        return result
    }

}
