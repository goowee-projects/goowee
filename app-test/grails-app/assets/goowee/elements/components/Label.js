class Label extends Component {

    static setNotification($element, value) {
        let $tag = $element.children('.component-notification');
        if (value == null || value === '') {
            $tag.remove();
            $element.removeClass('has-notification');
            return;
        }

        if (!$tag.length) {
            $tag = $('<span class="component-label tag component-notification"></span>').appendTo($element);
        }
        $tag.text(value);
        $element.addClass('has-notification');
    }

    static setText($element, value) {
        let $text = $element.find('.text');
        $text.html(value);
    }

    static setIcon($element, value) {
        let $icon = $element.find('i');
        $icon.removeClassesStartingWith('fa-');
        $icon.addClass(value);
    }

    static setReadonly($element, value) {
        // no-op
    }

    static setHtml($element, value) {
        let $notification = $element.children('.component-notification').detach();
        $element.html(value);
        $element.append($notification);
    }
}

Component.register(Label);
