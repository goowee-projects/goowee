//= require Component

let PageKeyboardEvent_hotkeys = new Map();
let PageKeyboardEvent_bufferElement = null;
let PageKeyboardEvent_bufferState = null;

class PageKeyboardEvent extends Component {

    static get hotkeys() { return PageKeyboardEvent_hotkeys }
    static get bufferElement() { return PageKeyboardEvent_bufferElement }
    static set bufferElement(value) { PageKeyboardEvent_bufferElement = value }
    static get bufferState() { return PageKeyboardEvent_bufferState }
    static set bufferState(value) { PageKeyboardEvent_bufferState = value }
    static get READING_SPEED_MS() { return 20 }
    static get BUFFER_TIMEOUT_MS() { return 500 }

    static get $self() { return $('#page-keyboard-event') }

    static getActiveContent() {
        return PageModal.isActive ? PageModal.$self : PageContent.$self;
    }

    static finalize($element, $root) {
        PageKeyboardEvent.initializeKeyboardEvents();
    }

    static initializeKeyboardEvents() {
        // Adding the same listener again is ignored by the browser. Keep its
        // original capture order so hotkeys run before other window handlers.
        window.addEventListener('keydown', PageKeyboardEvent.onKeyDownCapture, true);

        $(document)
            .off('keydown.pageKeyboardEvent keyup.pageKeyboardEvent')
            .on('keydown.pageKeyboardEvent', PageKeyboardEvent.onKeyPress)
            .on('keyup.pageKeyboardEvent', PageKeyboardEvent.onKeyUp);
        $(window).off('blur.pageKeyboardEvent').on('blur.pageKeyboardEvent', PageKeyboardEvent.onWindowBlur);

        if (PageKeyboardEvent.bufferElement && !document.documentElement.contains(PageKeyboardEvent.bufferElement)) {
            PageKeyboardEvent.bufferElement = null;
            PageKeyboardEvent.bufferState = null;
        }

        PageKeyboardEvent.hotkeys.clear();
        $('.component-link[data-21-hotkey-active]').removeAttr('data-21-hotkey-active');
        let $activeContent = PageKeyboardEvent.getActiveContent();
        let $hotkeyLinks = $activeContent
            ? $activeContent.find('.component-link[data-21-hotkey]:visible')
            : $('.component-link[data-21-hotkey]:visible');
        $hotkeyLinks.each(function () {
            PageKeyboardEvent.registerHotkey($(this));
        });

        PageKeyboardEvent.setHotkeysVisible(false);
    }

    static onKeyDownCapture(event) {
        PageKeyboardEvent.setHotkeysVisible(PageKeyboardEvent.isHotkeyModifierPressed(event));

        if (PageKeyboardEvent.onHotkey(event)) {
            event.stopImmediatePropagation();
        }
    }

    static onKeyPress(event) {
        PageKeyboardEvent.setHotkeysVisible(PageKeyboardEvent.isHotkeyModifierPressed(event));

        let $element = PageKeyboardEvent.$self;
        if (PageKeyboardEvent.onHotkey(event)) {
            return;
        }

        if (!Component.getProperty($element, 'enabled')) {
            return;
        }

        event.stopPropagation();

        let triggerKey = Component.getProperty($element, 'triggerKey');
        if (triggerKey == null) {
            return;
        }

        let hideInput = Component.getProperty($element, 'hideInput') === true;
        let reading = PageKeyboardEvent.readDevice(event);
        if (reading.isDevice) {
            if (triggerKey.length > 0 && reading.deviceId.length > 0 &&
                (event.target.tagName == 'A' || event.target.tagName == 'BUTTON')) {
                event.preventDefault();
            }

            let triggerEvent = Component.getEvent($element, 'keypress');
            if (triggerEvent && (event.target.tagName != 'INPUT' || !reading.printable || reading.checkMinTime || (hideInput && reading.scannerInput))) {
                if (!triggerEvent.params) triggerEvent.params = {};
                triggerEvent.params['_21ScannedValue'] = reading.deviceId;
                Transition.submit(triggerEvent);
            }
        }
    }

    static readDevice(event, options = {}) {
        let $element = PageKeyboardEvent.$self;
        let triggerKey = options.triggerKey != null ? options.triggerKey : Component.getProperty($element, 'triggerKey');
        let hideInput = options.hideInput != null ? options.hideInput : Component.getProperty($element, 'hideInput') === true;
        let averageSpeed = options.averageSpeed == null ? true : options.averageSpeed === true;
        let minimumCharacters = options.minimumCharacters == null ? 2 : options.minimumCharacters;
        let resetOnControlKeys = options.resetOnControlKeys == null ? true : options.resetOnControlKeys === true;
        let restoreInputOnRead = options.restoreInputOnRead == null ? true : options.restoreInputOnRead === true;

        if (triggerKey == null) {
            return {triggered: false, isDevice: false};
        }

        let now = performance.now();
        let printable = Control.isPrintable(event.keyCode);
        let state = PageKeyboardEvent.getBufferState();
        let timeInterval = state.lastKeyAt == null ? Infinity : now - state.lastKeyAt;
        if (timeInterval > PageKeyboardEvent.BUFFER_TIMEOUT_MS) {
            PageKeyboardEvent.resetBuffer();
            state = PageKeyboardEvent.getBufferState();
        }

        if (resetOnControlKeys && ['Backspace', 'Delete', 'Tab', 'ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown', 'Home', 'End'].includes(event.key)) {
            PageKeyboardEvent.resetBuffer();
            state = PageKeyboardEvent.getBufferState();
        }

        let previousKeyAt = state.lastKeyAt;
        let isModifierPressed = Control.isModifierPressed(event, state.lastKey);
        let checkMinTime = timeInterval < PageKeyboardEvent.READING_SPEED_MS;
        let currentInputState = hideInput && event.target.tagName == 'INPUT' && printable && !isModifierPressed
            ? PageKeyboardEvent.captureInputState(event.target)
            : null;

        if (triggerKey.length == 0) {
            state.buffer = event.key;
        } else if (printable && !event.ctrlKey && !event.altKey && !event.metaKey) {
            if (state.buffer.length == 0) {
                state.firstCharacterAt = now;
                state.targetValues = [];
            }

            if (restoreInputOnRead && currentInputState && !state.targetValues.some(value => value.target == event.target)) {
                state.targetValues.push(currentInputState);
            }
            state.buffer += event.key;
        }

        if (hideInput && triggerKey.length > 0 && !state.scannerInput && checkMinTime &&
            state.lastInterval < PageKeyboardEvent.READING_SPEED_MS && event.target.tagName == 'INPUT' &&
            state.priorInputState && state.previousInputState &&
            state.priorInputState.target === event.target && state.previousInputState.target === event.target) {
            PageKeyboardEvent.restoreInputState(state.priorInputState);
            state.scannerInput = true;
        }

        if (hideInput && state.scannerInput && event.target.tagName == 'INPUT' && printable && !isModifierPressed) {
            event.preventDefault();
        }

        state.lastKeyAt = now;
        state.lastKey = event.key;
        state.priorInputState = currentInputState ? state.previousInputState : state.priorInputState;
        state.previousInputState = currentInputState || state.previousInputState;
        state.lastInterval = timeInterval;

        let triggered = triggerKey.length == 0 || event.key == triggerKey;
        if (!triggered) {
            return {triggered: false, isDevice: false, printable: printable, checkMinTime: checkMinTime, scannerInput: state.scannerInput};
        }

        let duration = state.buffer.length > 1 ? previousKeyAt - state.firstCharacterAt : Infinity;
        let averageCharacterInterval = duration / (state.buffer.length - 1);
        let isDevice = triggerKey.length == 0 || (averageSpeed
            ? state.buffer.length >= minimumCharacters && averageCharacterInterval < PageKeyboardEvent.READING_SPEED_MS
            : state.buffer.length > 0 && (checkMinTime || (hideInput && state.scannerInput)));
        let deviceId = state.buffer;

        if (isDevice && hideInput && event.target.tagName == 'INPUT') {
            if (restoreInputOnRead) {
                state.targetValues.forEach(inputState => PageKeyboardEvent.restoreInputState(inputState));
            }
            if (state.scannerInput) {
                event.preventDefault();
            }
        }

        PageKeyboardEvent.resetBuffer();
        return {
            triggered: true,
            isDevice: isDevice,
            deviceId: deviceId,
            printable: printable,
            checkMinTime: checkMinTime,
            scannerInput: state.scannerInput,
        };
    }

    static getBufferState() {
        let $element = PageKeyboardEvent.$self;
        let element = $element[0];
        if (PageKeyboardEvent.bufferElement !== element || !PageKeyboardEvent.bufferState) {
            PageKeyboardEvent.bufferElement = element;
            PageKeyboardEvent.bufferState = PageKeyboardEvent.createBufferState();
        }
        return PageKeyboardEvent.bufferState;
    }

    static createBufferState() {
        return {
            buffer: '',
            lastKeyAt: null,
            lastKey: null,
            scannerInput: false,
            priorInputState: null,
            previousInputState: null,
            lastInterval: Infinity,
            firstCharacterAt: null,
            targetValues: [],
        };
    }

    static captureInputState(input) {
        let selectionStart = null;
        let selectionEnd = null;
        try {
            selectionStart = input.selectionStart;
            selectionEnd = input.selectionEnd;
        } catch (error) {
            // Some input types do not expose a text selection.
        }
        return {
            target: input,
            value: input.value,
            selectionStart: selectionStart,
            selectionEnd: selectionEnd,
        };
    }

    static restoreInputState(state) {
        if (!state || !state.target || !document.documentElement.contains(state.target)) {
            return;
        }
        state.target.value = state.value;
        if (state.selectionStart != null && state.selectionEnd != null) {
            try {
                state.target.setSelectionRange(state.selectionStart, state.selectionEnd);
            } catch (error) {
                // Some input types do not support text selections.
            }
        }
    }

    static resetBuffer() {
        let $element = PageKeyboardEvent.$self;
        if (!$element || !$element.length) {
            return;
        }
        PageKeyboardEvent.bufferElement = $element[0];
        PageKeyboardEvent.bufferState = PageKeyboardEvent.createBufferState();
    }

    static onKeyUp(event) {
        PageKeyboardEvent.setHotkeysVisible(PageKeyboardEvent.isHotkeyModifierPressed(event));
    }

    static onWindowBlur() {
        PageKeyboardEvent.setHotkeysVisible(false);
    }

    static setHotkeysVisible(visible) {
        $('body').toggleClass('hotkeys-visible', visible && !PageMessageBox.isActive);
    }

    static isHotkeyModifierPressed(event) {
        let os = Utils.getOS();
        if (os == 'Linux' || os == 'Windows') {
            let keyboardEvent = event.originalEvent || event;
            if (keyboardEvent.key == 'AltGraph') {
                return keyboardEvent.type == 'keydown';
            }
            return keyboardEvent.getModifierState?.('AltGraph') === true;
        }

        return event.metaKey;
    }

    static registerHotkey($element) {
        let element = $element[0];

        for (let [registeredHotkey, registeredElement] of PageKeyboardEvent.hotkeys) {
            if (registeredElement === element) {
                PageKeyboardEvent.hotkeys.delete(registeredHotkey);
            }
        }

        $element.removeAttr('data-21-hotkey-active');

        let hotkey = Component.getProperty($element, 'hotkey');
        if (typeof hotkey != 'string' || hotkey.length == 0) {
            return;
        }

        hotkey = hotkey.toLowerCase();
        let previousElement = PageKeyboardEvent.hotkeys.get(hotkey);
        if (previousElement && previousElement !== element) {
            $(previousElement).removeAttr('data-21-hotkey-active');
        }

        PageKeyboardEvent.hotkeys.set(hotkey, element);
        let label = /^f(1[3-9]|2[0-4])$/.test(hotkey)
            ? 'SHIFT + F' + (Number(hotkey.substring(1)) - 12)
            : Component.getProperty($element, 'hotkey');
        $element.attr('data-21-hotkey-label', label);
        $element.attr('data-21-hotkey-active', '');
    }

    static onHotkey(event) {
        if (PageMessageBox.isActive) {
            return false;
        }

        let hotkey = PageKeyboardEvent.normalizeKey(event.key, event.shiftKey);
        let element = PageKeyboardEvent.hotkeys.get(hotkey);
        if (!element) {
            return false;
        }

        if (!document.documentElement.contains(element)) {
            PageKeyboardEvent.hotkeys.delete(hotkey);
            return false;
        }

        let $activeContent = PageKeyboardEvent.getActiveContent();
        if ($activeContent && (!$activeContent.length || !$activeContent[0].contains(element))) {
            PageKeyboardEvent.hotkeys.delete(hotkey);
            return false;
        }

        let $link = $(element);
        let registeredHotkey = Component.getProperty($link, 'hotkey');
        if (typeof registeredHotkey != 'string' || registeredHotkey.toLowerCase() != hotkey ||
            !Component.getDisplay($link) || !Component.getVisible($link) ||
            Component.getProperty($link, 'readonly') === true || $link.is('[disabled]') ||
            !PageKeyboardEvent.matchesHotkey(hotkey, event)) {
            return false;
        }

        event.preventDefault();
        event.stopPropagation();
        if (!event.repeat) {
            $link.trigger('click');
        }
        return true;
    }

    static matchesHotkey(hotkey, event) {
        if (typeof hotkey != 'string') {
            return false;
        }

        let key = PageKeyboardEvent.normalizeKey(event.key, event.shiftKey);
        return PageKeyboardEvent.isHotkeyModifierPressed(event) && key == hotkey.toLowerCase();
    }

    static normalizeKey(key, shiftKey = false) {
        let normalized = key.toLowerCase();
        if (shiftKey && /^f([1-9]|1[0-2])$/.test(normalized)) {
            return 'f' + (Number(normalized.substring(1)) + 12);
        }
        let aliases = {
            return: 'enter',
        };
        return aliases[normalized] || normalized;
    }
}

Component.register(PageKeyboardEvent);
