class Label extends Component {

    static setBadge($element, value) {
        let $badge = $element.children('.component-badge');
        if (value == null || value === '') {
            $badge.remove();
            $element.removeClass('has-badge');
            return;
        }

        if (!$badge.length) {
            $badge = $('<span class="badge rounded-pill position-absolute top-0 start-100 component-badge"></span>').appendTo($element);
        }
        $badge.text(value);
        $element.addClass('has-badge');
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
        let $badge = $element.children('.component-badge').detach();
        $element.html(value);
        $element.append($badge);
    }
}

Component.register(Label);
