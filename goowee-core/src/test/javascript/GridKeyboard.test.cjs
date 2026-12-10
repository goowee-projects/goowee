/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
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
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { test } = require('node:test');

for (const moduleName of ['goowee-core', 'app-test']) {
    test(`${moduleName}: shared keyboard selection activates click events`, () => {
        const element = {};
        let clickEvent = {event: 'click'};
        let readonly = false;
        let activated = 0;
        const $element = {
            is(selector) {
                assert.equal(selector, '[disabled]');
                return false;
            },
        };
        const context = vm.createContext({
            $: value => value === element ? $element : value,
            Transition: {
                triggerEvent(value, eventName) {
                    assert.equal(value, $element);
                    assert.equal(eventName, 'click');
                    activated++;
                },
            },
        });
        const source = path.resolve(__dirname, '../../../..', moduleName,
            'grails-app/assets/goowee/elements/base/Component.js');
        vm.runInContext(fs.readFileSync(source, 'utf8'), context);
        const Component = vm.runInContext('Component', context);
        Component.getEvent = (value, eventName) => {
            assert.equal(value, $element);
            assert.equal(eventName, 'click');
            return clickEvent;
        };
        Component.getReadonly = value => {
            assert.equal(value, $element);
            return readonly;
        };

        for (const key of ['Enter', ' ']) {
            let prevented = false;
            Component.onKeyboardSelection({
                target: element,
                currentTarget: element,
                key,
                repeat: false,
                preventDefault() { prevented = true; },
            });
            assert.equal(prevented, true);
        }
        assert.equal(activated, 2);

        Component.onKeyboardSelection({
            target: element,
            currentTarget: element,
            key: 'Enter',
            repeat: true,
            preventDefault() {},
        });
        readonly = true;
        Component.onKeyboardSelection({
            target: element,
            currentTarget: element,
            key: 'Enter',
            preventDefault() {},
        });
        readonly = false;
        clickEvent = null;
        Component.onKeyboardSelection({
            target: element,
            currentTarget: element,
            key: 'Enter',
            preventDefault() {},
        });
        assert.equal(activated, 2);

        Component.onKeyboardSelection({
            target: {},
            currentTarget: element,
            key: 'Enter',
            preventDefault() { assert.fail('Nested controls keep their own keyboard behavior'); },
        });
        assert.equal(activated, 2);
    });

    test(`${moduleName}: finalizes nested click targets from the inside out`, () => {
        const root = {};
        const outer = {};
        const inner = {};
        const initialized = [];
        const elements = [root, outer, inner];
        const $elements = {
            get() { return elements; },
        };
        const keyboardHandler = {};
        const $body = {
            off(name, selector) {
                assert.equal(name, 'keydown.componentKeyboardSelection');
                assert.equal(selector, '.component-keyboard-selectable');
                return this;
            },
            on(name, selector, handler) {
                assert.equal(name, 'keydown.componentKeyboardSelection');
                assert.equal(selector, '.component-keyboard-selectable');
                keyboardHandler.handler = handler;
                return this;
            },
        };
        const $root = {
            find(selector) {
                assert.equal(selector, '[data-21-component], [data-21-control]');
                return {
                    add() { return $elements; },
                };
            },
            filter(selector) {
                assert.equal(selector, '[data-21-component], [data-21-control]');
                return {};
            },
        };
        const context = vm.createContext({
            $: value => value,
            Page: {$self: $body},
        });
        const source = path.resolve(__dirname, '../../../..', moduleName,
            'grails-app/assets/goowee/elements/base/Component.js');
        vm.runInContext(fs.readFileSync(source, 'utf8'), context);
        const Component = vm.runInContext('Component', context);
        Component.setKeyboardSelection = element => initialized.push(element);

        Component.finalizeKeyboardSelection($root);

        assert.deepEqual(initialized, [inner, outer, root]);
        assert.equal(typeof keyboardHandler.handler, 'function');
    });
}
