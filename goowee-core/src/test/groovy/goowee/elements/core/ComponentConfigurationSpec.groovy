/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.
 * The ASF licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the
 * License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.elements.core

import goowee.elements.components.Header
import grails.util.GrailsWebMockUtil
import org.springframework.web.context.request.RequestContextHolder
import spock.lang.Specification

class ComponentConfigurationSpec extends Specification {

    def setup() {
        GrailsWebMockUtil.bindMockWebRequest()
    }

    def cleanup() {
        RequestContextHolder.resetRequestAttributes()
    }

    void 'updates derived RGB values when component colors are changed'() {
        given:
        Header header = new Header(id: 'header')

        when:
        header.mainTextColor = '#123456'
        header.mainBackgroundColor = '#234567'
        header.mainForegroundColor = '#345678'
        header.frameTextColor = '#456789'
        header.frameBackgroundColor = '#56789a'
        header.primaryTextColor = '#6789ab'
        header.primaryBackgroundColor = '#789abc'
        header.primaryBackgroundColorAlpha = 0.4d
        header.secondaryTextColor = '#89abcd'
        header.secondaryBackgroundColor = '#9abcde'
        header.indicatorColor = '#abcdef'

        then:
        header.mainTextColorInt == [18, 52, 86]
        header.mainBackgroundColorInt == [35, 69, 103]
        header.mainForegroundColorInt == [52, 86, 120]
        header.frameTextColorInt == [69, 103, 137]
        header.frameBackgroundColorInt == [86, 120, 154]
        header.primaryTextColorInt == [103, 137, 171]
        header.primaryBackgroundColorInt == [120, 154, 188]
        header.primaryBackgroundColorShade == 'rgba(120, 154, 188, 0.4) !important'
        header.secondaryTextColorInt == [137, 171, 205]
        header.secondaryBackgroundColorInt == [154, 188, 222]
        header.indicatorColorInt == [171, 205, 239]
    }
}
