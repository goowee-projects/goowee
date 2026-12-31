/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.gradle

import groovy.transform.CompileStatic

import java.util.regex.Matcher
import java.util.regex.Pattern

@CompileStatic
class GspWhitespaceProcessor {

    private static final Pattern WHITESPACE = Pattern.compile('\\s+')
    private static final Pattern HTML_COMMENTS = Pattern.compile('(?s)<!--.*?-->')
    private static final Pattern GSP_CODE = Pattern.compile('(?s)(<%|\\$\\{|</?[A-Za-z][A-Za-z0-9_.-]*:)')
    private static final Pattern SCRIPT_STYLE_BLOCKS = Pattern.compile('''(?is)(<(script|style)\\b(?:"[^"]*"|'[^']*'|[^>])*?>)(.*?)(</\\2\\s*>)''')

    static String strip(String source) {
        String input = source
        Matcher blocks = SCRIPT_STYLE_BLOCKS.matcher(input)
        StringBuilder withoutCodeComments = new StringBuilder(input.length())
        int previousEnd = 0

        while (blocks.find()) {
            withoutCodeComments.append(removeHtmlComments(input.substring(previousEnd, blocks.start())))
            withoutCodeComments.append(blocks.group(1))
            boolean javascript = blocks.group(2).equalsIgnoreCase('script')
            withoutCodeComments.append(removeCodeComments(blocks.group(3), javascript))
            withoutCodeComments.append(blocks.group(4))
            previousEnd = blocks.end()
        }

        withoutCodeComments.append(removeHtmlComments(input.substring(previousEnd)))
        return WHITESPACE.matcher(withoutCodeComments).replaceAll(' ')
    }

    private static String removeHtmlComments(String source) {
        Matcher comments = HTML_COMMENTS.matcher(source)
        StringBuilder result = new StringBuilder(source.length())
        int previousEnd = 0

        while (comments.find()) {
            result.append(source.substring(previousEnd, comments.start()))
            String comment = comments.group()
            result.append(GSP_CODE.matcher(comment).find() ? comment : ' ')
            previousEnd = comments.end()
        }

        result.append(source.substring(previousEnd))
        return result.toString()
    }

    private static String removeCodeComments(String source, boolean javascript) {
        StringBuilder result = new StringBuilder(source.length())
        char quote = '\u0000'
        boolean escaped = false
        int index = 0

        while (index < source.length()) {
            char current = source.charAt(index)
            if (quote != '\u0000') {
                result.append(current)
                if (escaped) {
                    escaped = false
                } else if (current == '\\') {
                    escaped = true
                } else if (current == quote) {
                    quote = '\u0000'
                }
                index++
            } else if (current == '\'' || current == '"' || javascript && current == '`') {
                quote = current
                result.append(current)
                index++
            } else if (source.startsWith('<!--', index)) {
                result.append(' ')
                int commentEnd = source.indexOf('-->', index + 4)
                index = commentEnd < 0 ? source.length() : commentEnd + 3
            } else if (current == '/' && index + 1 < source.length() && source.charAt(index + 1) == '*') {
                result.append(' ')
                int commentEnd = source.indexOf('*/', index + 2)
                index = commentEnd < 0 ? source.length() : commentEnd + 2
            } else if (javascript && current == '/' && index + 1 < source.length() && source.charAt(index + 1) == '/') {
                result.append(' ')
                index += 2
                while (index < source.length() && source.charAt(index) != '\r' && source.charAt(index) != '\n') {
                    index++
                }
            } else {
                result.append(current)
                index++
            }
        }

        return result.toString()
    }
}
