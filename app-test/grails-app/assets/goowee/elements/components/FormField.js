class FormField extends Component {

    static initialize($element) {
        $element.off('.formField');
        $element.on('control:nullable.formField', '[data-21-control]', (event, value) => {
            FormField.setNullable($element, value);
        });
        $element.on('control:readonly.formField', '[data-21-control]', (event, value) => {
            let nullable = value ? true : Component.getProperty($(event.target), 'nullable');
            FormField.setNullable($element, nullable);
        });
        $element.on('control:error.formField', '[data-21-control]', (event, value) => {
            FormField.setErrorMessage($element, value);
        });
    }

    static setLabel($element, value) {
        let $label = $element.find('label');
        $label.find('span').text(value);
    }

    static setNullable($element, value) {
        let $labelAsterisk = $element.find('label i');
        Component.setDisplay($labelAsterisk, !value);
    }

    static setError($element, value) {
        Control.setError($element.find('[data-21-control]'), value);
    }

    static setErrorMessage($element, value) {
        LoadingScreen.show(false);
        let $errorMessage = $element.find('.error-message');

        if (value) {
            $errorMessage.find('span').html(value);
            Component.setDisplay($errorMessage, true);

        } else {
            $errorMessage.find('span').html('');
            Component.setDisplay($errorMessage, false);
        }
    }

    static setReadonly($element, value) {
        Component.setReadonly($element, value);

        if (value) {
            FormField.setNullable($element, true);

        } else {
            let $control = $element.find('[data-21-control]');
            let nullable = Component.getProperty($control, 'nullable');
            FormField.setNullable($element, nullable);
        }
    }
}

Component.register(FormField);
