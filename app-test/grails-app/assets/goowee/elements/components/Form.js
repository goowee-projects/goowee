class Form extends Component {

    static finalize($element, $root) {
        let properties = Component.getProperties($element);
        if (!Elements.isMobileDevice && properties.autofocus) {
            requestAnimationFrame(function() { Form.setFocusOnFirstField($element, $root) });
        }
    }

    static setFocusOnFirstField($element, $root) {
        if ($root.find('[data-21-component="Form"]').has(document.activeElement).length) {
            return;
        }

        let $controls = $element.find('[data-21-control]');
        for (let element of $controls) {
            let $control = $(element);
            let control = Control.getByElement($control);
            let isVisible = Elements.callMethod($control, control, 'getDisplay');
            let isReadonly = Elements.callMethod($control, control, 'getReadonly');

            if (isVisible && !isReadonly) {
                Component.setFocus($control, true);
                break;
            }
        }
    }

    static setErrors($element, value) {
        LoadingScreen.show(false);
        if (PageModal.isActive) {
            PageModal.show();
        }

        Form.resetErrors($element);

        let errors = value.errors;
        for (let error of errors) {
            let $field;
            let message;

            if (error.field) {
                // let controlIdParts = error.field.split('.');
                // let controlId = controlIdParts.shift();
                let fieldId = error.field + 'Field';

                $field = Elements.getElementById(fieldId, $element);
                message = error.message;

            } else {
                message = error.message;
                PageMessageBox.info(null, {infoMessage: message});
                return;
            }

            let $control = $field.find('[data-21-control]');
            if ($control.length) {
                Control.setError($control, message);
            } else {
                FormField.setError($field, message);
            }
        }
    }

    static resetErrors($element) {
        $element.find('[data-21-component="FormField"]').each(function () {
            let $field = $(this);
            let $control = $field.find('[data-21-control]');
            if ($control.length) {
                Control.setError($control, null);
            } else {
                FormField.setError($field, null);
            }
        });
    }
}

Component.register(Form);
