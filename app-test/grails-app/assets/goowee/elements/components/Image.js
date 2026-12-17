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

// Use GooweeImage to avoid conflicting with JavaScript's built-in Image object.
class GooweeImage extends Component {

    static finalize($element) {
        $element.off('click.image').on('click.image', GooweeImage.onClick);
    }

    static onClick(event) {
        let $element = $(event.currentTarget);
        if (Component.getReadonly($element)) {
            return;
        }

        Transition.triggerEvent($element, 'click');
    }

    static setTagText($element, value) {
        let $tag = $element.parent().children('.component-image-tag');
        if ($tag.length) {
            $tag.text(value == null ? '' : value);
        }
    }

}

Component.register(GooweeImage, 'Image');
