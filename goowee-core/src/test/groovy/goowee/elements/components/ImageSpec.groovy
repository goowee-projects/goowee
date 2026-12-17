/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to you under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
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

import grails.util.GrailsWebMockUtil
import org.springframework.web.context.request.RequestContextHolder
import spock.lang.Specification

class ImageSpec extends Specification {

    def setup() {
        GrailsWebMockUtil.bindMockWebRequest()
    }

    def cleanup() {
        RequestContextHolder.resetRequestAttributes()
    }

    void 'configures a click event'() {
        when:
        Image image = new Image(id: 'logo', image: 'logo.png', onClick: 'onClickLogo')

        then:
        image.hasEvent('click')
        image.getEvent('click').action == 'onClickLogo'
        image.getEvent('click').submit == ['logo']
    }

    void 'configures an optional tag and its placement'() {
        when:
        Image image = new Image(id: 'logo', image: 'logo.png', tagText: 'Tenant', tag: ImageTag.TOP_RIGHT)

        then:
        image.tagText == 'Tenant'
        image.tag == ImageTag.TOP_RIGHT
    }

    void 'defaults tag placement to the bottom center when tag text is provided'() {
        expect:
        new Image(id: 'logo', image: 'logo.png', tagText: 'Tenant').tag == ImageTag.BOTTOM_CENTER
    }

    void 'does not configure a tag by default'() {
        expect:
        new Image(id: 'logo', image: 'logo.png').tag == null
    }

    void 'configures a tag without text when its position is provided'() {
        expect:
        new Image(id: 'logo', image: 'logo.png', tag: ImageTag.TOP_RIGHT).tag == ImageTag.TOP_RIGHT
    }

    void 'includes padding in the image tag inset'() {
        expect:
        new Image(id: 'logo', image: 'logo.png', padding: 1d).cssStyle ==
            ' --component-image-padding: 1.0rem; padding: 1.0rem;'
    }

    void 'defaults fit to unset and respects rows'() {
        when:
        Image image = new Image(id: 'logo', image: 'logo.png')

        then:
        image.fit == null
        image.containerSpecs.multiline
    }

    void 'uses rows for crop alignment modes and ignores them for full width'() {
        expect:
        new Image(id: 'logo', image: 'logo.png', fit: fit).containerSpecs.multiline == (fit != ImageFit.FULL)

        where:
        fit << [
            ImageFit.FULL,
            ImageFit.WIDTH_TOP, ImageFit.WIDTH_MIDDLE, ImageFit.WIDTH_BOTTOM,
            ImageFit.HEIGHT_LEFT, ImageFit.HEIGHT_CENTER, ImageFit.HEIGHT_RIGHT,
        ]
    }

    void 'exposes the width and height fit modes'() {
        expect:
        ImageFit.values()*.name() == [
            'FULL', 'WIDTH_TOP', 'WIDTH_MIDDLE', 'WIDTH_BOTTOM',
            'HEIGHT_LEFT', 'HEIGHT_CENTER', 'HEIGHT_RIGHT',
        ]
    }

    void 'fit has no effect when the aspect ratio is not preserved'() {
        expect:
        new Image(id: 'logo', image: 'logo.png', keepAspectRatio: false, fit: ImageFit.FULL).containerSpecs.multiline
    }

    void 'supports all tag placements'() {
        expect:
        ImageTag.values()*.name() == [
            'BOTTOM_LEFT', 'BOTTOM_CENTER', 'BOTTOM_RIGHT',
            'TOP_LEFT', 'TOP_CENTER', 'TOP_RIGHT',
            'MIDDLE_LEFT', 'MIDDLE_CENTER', 'MIDDLE_RIGHT',
        ]
    }

    void 'applies tag colors and uses text color for the border'() {
        when:
        Image image = new Image(
            id: 'logo',
            image: 'logo.png',
            tagText: 'Tenant',
            tagBackgroundColor: '#112233',
            tagTextColor: '#ffffff',
        )

        then:
        image.tagCssStyle == ' background-color: #112233; color: #ffffff; border-color: #ffffff;'
    }

    void 'uses provided tag colors without changing their values'() {
        when:
        Image image = new Image(
            id: 'logo',
            image: 'logo.png',
            tagText: 'Tenant',
            tagBackgroundColor: 'var(--tenant-tag-bg)',
            tagTextColor: 'var(--tenant-tag-text)',
        )

        then:
        image.tagCssStyle == ' background-color: var(--tenant-tag-bg); color: var(--tenant-tag-text); border-color: var(--tenant-tag-text);'
    }

}
