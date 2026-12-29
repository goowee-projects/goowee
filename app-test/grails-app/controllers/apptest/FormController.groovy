/*
 * Copyright 2021 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package apptest

import goowee.application.GooweeApplication
import goowee.elements.ElementsController
import goowee.elements.components.*
import goowee.elements.contents.ContentForm
import goowee.elements.controls.*
import goowee.elements.core.Hotkey
import goowee.elements.style.*
import goowee.types.QuantityService
import goowee.types.QuantityUnit

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.ThreadLocalRandom

class FormController implements ElementsController {

    GooweeApplication gooweeApplication
    QuantityService quantityService
    PersonService personService

    def index() {
        def c = createContent(ContentForm)
        c.header.removeNextButton()
        c.form.with {
            addField(
                class: Button,
                id: 'button1',
                action: 'edit',
                submit: 'form',
                stretch: true,
                cols: 6,
            )
            addField(
                class: Button,
                id: 'changeColor',
                action: 'changeColor',
                text: 'Change color',
                icon: 'fa-palette',
                cols: 6,
            )
            addField(
                class: Header,
                id: 'header',
                text: 'Options',
                cols: 12,
            )
            addField(
                class: Checkbox,
                id: 'modal',
                displayLabel: false,
                help: 'This is a help message in a bottle',
                cols: 3,
            )
            addField(
                class: Checkbox,
                id: 'small',
                displayLabel: false,
                cols: 3,
            )
            addField(
                class: Checkbox,
                id: 'large',
                displayLabel: false,
                cols: 3,
            )
            addField(
                class: Checkbox,
                id: 'fullscreen',
                displayLabel: false,
                cols: 3,
            )
            addField(
                class: Checkbox,
                id: 'closeButton',
                displayLabel: false,
                cols: 6,
            )
            addField(
                class: Checkbox,
                id: 'isReadonly',
                displayLabel: false,
                cols: 6,
            )
            addField(
                class: Select,
                id: 'animate',
                optionsFromList: ['fade', 'next', 'back'],
                textStyle: [TextStyle.BOLD, TextStyle.MONOSPACE],
                defaultValue: 'fade',
                displayLabel: false,
                cols: 6,
            )
        }

        display content: c
    }

    def changeColor() {
        ThreadLocalRandom random = ThreadLocalRandom.current()
        int red = random.nextInt(64, 192)
        int green = random.nextInt(64, 192)
        int blue = random.nextInt(64, 192)
        String primaryBackgroundColor = String.format(
            Locale.ROOT,
            '#%02X%02X%02X',
            red,
            green,
            blue,
        )

        overrideColors(
            primaryBackgroundColor: primaryBackgroundColor,
            primaryTextColor: '#ffffff',
        )
        display action: 'index'
    }

    def edit() {
        def modal = requireParam('modal')
        def small = requireParam('small')
        def large = requireParam('large')
        def fullscreen = requireParam('fullscreen')
        def closeButton = requireParam('closeButton')
        def isReadonly = requireParam('isReadonly')
        def animate = requireParam('animate')

        gooweeApplication.registerTransformer('PERSON') {
            return "PERSON_TRANS [${it.id}] - ${it.id}"
        }
        gooweeApplication.registerTransformer('CUSTOM_TRANSFORMER') {
            return "CUSTOM_TRANS [${it.key}] - ${it.id} ${it.lastname}"
        }

        gooweeApplication.registerPrettyPrinter('OBJ2TEXT', '${it.name}')

        setReturnPoint()

        println "PERSON: " + params.person

        def c = createContent(ContentForm)
        c.header.with {
            addBackButton(
                action: 'index',
                animate: (animate ? 'back' : null)
            )

            nextButton.with {
                addAction(action: 'pluto')
            }
        }

        c.form.with {
            readonly = isReadonly
            def user1 = addField(
                class: Select,
                id: 'user1',
                optionsFromRecordset: personService.list(),
                keys: ['id'],
                value: params.person,
                help: 'This is a help message for anyone who has no idea what to do',
            )/*.on(
                    event: 'create',
                    controller: 'crud',
                    action: 'create',
                    modal: modal,
                    animate: (animate ? 'next' : null),
                    large: large,
                    params: [
                            embedded: true,
                    ],
            )*/
            user1.component.addAction(
                action: 'index',
                icon: 'fa-truck',
            )
            user1.component.addAction(
                action: 'index',
                icon: 'fa-car',
            )
            user1.component.addAction(
                controller: 'crud',
                action: 'create',
                text: '',
                icon: 'fa-plus',
                modal: modal,
                animate: animate,
                large: large,
                fullscreen: fullscreen,
                params: [
                    embedded: true,
                    animate : animate,
                ],
            )
            addField(
                class: Select,
                id: 'userTrans',
                optionsFromRecordset: personService.list(),
                transformer: 'PERSON',
                textStyle: [TextStyle.LINE_THROUGH, TextStyle.MONOSPACE],
                help: 'Help me, please!',
            )
            addField(
                class: Select,
                id: 'curtomTrans',
                optionsFromRecordset: [
                    [key: 1, name: 'Mario', lastname: 'Rossi'],
                    [key: 2, name: 'Giuseppe', lastname: 'Verdi'],
                ],
                transformer: 'CUSTOM_TRANSFORMER',
                search: false,
                keys: ['key'],
                value: 2,
            )
            addField(
                class: TextField,
                id: 'textfield',
                maxSize: 50,
                displayMaxSize: true,
                textTransform: TextTransform.UPPERCASE,
                help: 'This is a help message for anyone who has no idea what to do',
            )
            addField(
                class: TextField,
                id: 'textfield2',
                value: [name: 'pippo'],
                prettyPrinter: 'OBJ2TEXT',
                help: 'This is a help message for anyone who has no idea what to do',
                helpCollapsed: true,
            )
            def textfieldActions = addField(
                class: TextField,
                id: 'textfieldActions',
                prefix: 'PIPPO',
                textStyle: [TextStyle.LINE_THROUGH, TextStyle.MONOSPACE],
            )
            textfieldActions.component.addAction(
                action: 'index',
                submit: 'form',
                icon: 'fa-truck',
            )
            textfieldActions.component.addAction(
                action: 'index',
                submit: 'form',
                icon: 'fa-car',
            )
            addField(
                class: NumberField,
                id: 'numberfield',
                value: 0,
                cols: 3,
            ).component.addAction(
                action: 'increment',
                submit: 'form',
                icon: 'fa-plus',
                text: '',
            ).addAction(
                action: 'decrement',
                submit: 'form',
                icon: 'fa-minus',
                text: '',
            )
            addField(
                class: NumberField,
                id: 'numberfieldJS',
                value: 0,
                cols: 3,
            ).component.addAction(
                call: 'incrementNumberfieldJS',
                icon: 'fa-plus',
                text: '',
            ).addAction(
                call: 'decrementNumberfieldJS',
                icon: 'fa-minus',
                text: '',
            )
            addField(
                class: EmailField,
                id: 'emailfield',
                placeholder: 'me@mail.com',
                cols: 6,
            )
            addField(
                class: UrlField,
                id: 'urlfield',
                cols: 6,
            )
            addField(
                class: PasswordField,
                id: 'passwordfield',
                cols: 6,
            )
            addField(
                class: QuantityField,
                id: 'quantityfield',
                defaultUnit: QuantityUnit.KM,
                availableUnits: quantityService.listAllUnits(),
                cols: 6,
            )
            addField(
                class: MoneyField,
                id: 'moneyfield',
                cols: 6,
            )
            addField(
                class: HiddenField,
                id: 'percentageEnabled',
                value: true,
            )
            addField(
                class: ProgressBar,
                id: 'progress',
                value: 70,
                max: 140,
                cols: 9,
            )
            addField(
                class: Button,
                id: 'progressButton',
                text: '-',
                action: 'decrementProgress',
                submit: 'progress',
                group: true,
                loading: false,
                cols: 3,
            ).component.addAction(
                action: 'incrementProgress',
                text: '+',
                submit: 'progress',
                loading: false,
            ).addAction(
                action: 'onTogglePercentage',
                id: 'percentage',
                submit: 'percentageEnabled',
                text: '%',
                badge: 'on',
                hotkey: Hotkey.F1,
                loading: false,
            )
            addField(
                class: ProgressBar,
                id: 'progress2',
                value: 70,
                cols: 9,
            )
            addField(
                class: Button,
                id: 'progressButton2',
                text: 'Indefinite',
                badge: 'X',
                readonly: true,
                cols: 3,
            )
            addField(
                class: Header,
                id: 'imageHeader',
                text: 'Images',
                cols: 12,
            )
            addField(
                class: Image,
                id: 'loginBackground',
                image: linkPublicResource('brand/login-background.jpg'),
                tag: ImageTag.BOTTOM_CENTER,
                tagText: 'PRESERVE ASPECT RATIO',
                backgroundColor: 'black',
                displayLabel: false,
                cols: 6,
                rows: 6,
            )
            addField(
                class: Image,
                id: 'logo',
                image: linkPublicResource('brand/logo.png'),
                tag: ImageTag.BOTTOM_CENTER,
                tagText: 'WITH PADDING',
                padding: 1,
                backgroundColor: 'black',
                displayLabel: false,
                cols: 6,
                rows: 6,
            )
            addField(
                class: Image,
                id: 'loginBackground2',
                image: linkPublicResource('brand/login-background.jpg'),
                tag: ImageTag.BOTTOM_RIGHT,
                tagText: 'STRETCH TO FILL',
                keepAspectRatio: false,
                displayLabel: false,
                cols: 12,
                rows: 6,
            )
            addField(
                class: Header,
                id: 'imageFitHeader',
                text: 'Image fit',
                cols: 12,
            )
            addField(
                class: Image,
                id: 'loginBackground3',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.FULL,
                tag: ImageTag.MIDDLE_CENTER,
                tagText: 'FULL',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 3,
                rows: 2,
            )
            addField(
                class: Image,
                id: 'loginBackgroundTop',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.WIDTH_TOP,
                tag: ImageTag.TOP_CENTER,
                tagText: 'WIDTH_TOP',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 3,
                rows: 2,
            )
            addField(
                class: Image,
                id: 'loginBackgroundMiddle',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.WIDTH_MIDDLE,
                tag: ImageTag.MIDDLE_CENTER,
                tagText: 'WIDTH_MIDDLE',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 3,
                rows: 2,
            )
            addField(
                class: Image,
                id: 'loginBackgroundBottom',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.WIDTH_BOTTOM,
                tag: ImageTag.BOTTOM_CENTER,
                tagText: 'WIDTH_BOTTOM',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 3,
                rows: 2,
            )
            addField(
                class: Image,
                id: 'loginBackgroundHeightLeft',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.HEIGHT_LEFT,
                tag: ImageTag.BOTTOM_CENTER,
                tagText: 'HEIGHT LEFT',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 4,
                rows: 2,
            )
            addField(
                class: Image,
                id: 'loginBackgroundHeightCenter',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.HEIGHT_CENTER,
                tag: ImageTag.BOTTOM_CENTER,
                tagText: 'HEIGHT CENTER',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 4,
                rows: 2,
            )
            addField(
                class: Image,
                id: 'loginBackgroundHeightBottom',
                image: linkPublicResource('brand/login-background.jpg'),
                fit: ImageFit.HEIGHT_RIGHT,
                tag: ImageTag.BOTTOM_CENTER,
                tagText: 'HEIGHT RIGHT',
                backgroundColor: mainBackgroundColor,
                displayLabel: false,
                cols: 4,
                rows: 2,
            )
            addField(
                class: Header,
                id: 'imageTagPlacementHeader',
                text: 'Image tag placement',
                cols: 12,
            )
            List<List<ImageTag>> tagPlacementRows = [
                [ImageTag.TOP_LEFT, ImageTag.TOP_CENTER, ImageTag.TOP_RIGHT],
                [ImageTag.MIDDLE_LEFT, ImageTag.MIDDLE_CENTER, ImageTag.MIDDLE_RIGHT],
                [ImageTag.BOTTOM_LEFT, ImageTag.BOTTOM_CENTER, ImageTag.BOTTOM_RIGHT],
            ]
            List<Map<String, String>> tagColorSchemes = [
                [background: Color.DANGER_BACKGROUND, text: Color.DANGER_TEXT],
                [background: Color.WARNING_BACKGROUND, text: Color.WARNING_TEXT],
                [background: Color.SUCCESS_BACKGROUND, text: Color.SUCCESS_TEXT],
                [background: Color.INFO_BACKGROUND, text: Color.INFO_TEXT],
            ]
            for (List<ImageTag> placements in tagPlacementRows) {
                for (ImageTag placement in placements) {
                    Map<String, String> tagColors = tagColorSchemes[placement.ordinal() % tagColorSchemes.size()]
                    addField(
                        class: Image,
                        id: "tagPlacement${placement.name()}",
                        image: linkPublicResource('brand/login-background.jpg'),
                        fit: ImageFit.WIDTH_MIDDLE,
                        tag: placement,
                        tagText: placement.name().replace('_', ' '),
                        tagBackgroundColor: tagColors.background,
                        tagTextColor: tagColors.text,
                        onClick: 'onPlacementImageClick',
                        displayLabel: false,
                        cols: 4,
                        colsSmall: 4,
                        rows: 3,
                    )
                }
            }
            addField(
                class: Upload,
                id: 'upload1',
            )

            addField(
                class: Upload,
                id: 'upload2',
                dragAndDrop: false,
            )
            addField(
                class: Button,
                id: 'button',
                stretch: true,
                primary: true,
            ).component.addAction(action: 'anotherAction1')
                .addAction(action: 'anotherAction2')
                .addAction(action: 'anotherAction3')
                .addAction(action: 'anotherAction4')

            def buttonGroup = addField(
                class: Button,
                id: 'buttonGroup',
                stretch: true,
                group: true,
                backgroundColor: Color.DANGER_BACKGROUND,
                textColor: Color.DANGER_TEXT,
            ).component as Button
            buttonGroup.addAction(action: 'anotherAction1', backgroundColor: Color.WARNING_BACKGROUND, textColor: Color.WARNING_TEXT)
            buttonGroup.addAction(action: 'anotherAction2', backgroundColor: Color.SUCCESS_BACKGROUND, textColor: Color.SUCCESS_TEXT)
            buttonGroup.addAction(action: 'anotherAction3', backgroundColor: Color.INFO_BACKGROUND, textColor: Color.INFO_TEXT)
            buttonGroup.addAction(action: 'anotherAction4', backgroundColor: mainBackgroundColor, textColor: Color.DISABLED_TEXT)

            addField(
                class: Button,
                id: 'buttonOverflow1',
                text: 'This is a very long text that overflows',
                stretch: true,
                primary: true,
                cols: 3,
            ).component.addAction(action: 'buttonOverflow1Action1')
            addField(
                class: Button,
                id: 'buttonOverflow2',
                text: 'This is a very long text that overflows',
                stretch: true,
                primary: true,
                cols: 3,
            )
            addField(
                class: Button,
                id: 'buttonOverflow3',
                text: 'This is a very long text that overflows',
                stretch: true,
                primary: true,
                cols: 3,
            )
            addField(
                class: Button,
                id: 'buttonOverflow4',
                text: 'This is a very long text that overflows',
                stretch: true,
                primary: true,
                cols: 3,
            ).component.addAction(action: 'buttonOverflow4Action1')

            addField(
                class: Header,
                id: 'header',
                icon: 'fa-car',
            )
            addField(
                class: Header,
                id: 'anotherHeader',
                icon: 'fa-truck',
            )
            addField(
                class: DateField,
                id: 'datefield',
                help: 'This is a help message for anyone who has no idea what to do',
                cols: 6,
            )
            addField(
                class: TimeField,
                id: 'timefield',
                cols: 6,
            )
            addField(
                class: DateTimeField,
                id: 'datetimefield',
                cols: 6,
            )
            addField(
                class: Select,
                id: 'user2',
                optionsFromRecordset: personService.list(),
                multiple: true,
                keys: ['id'],
                search: false,
            )
            addField(
                class: Checkbox,
                id: 'checkbox',
                textArgs: ['ARG_1'],
                help: 'This is a help message for anyone who has no idea what to do',
                onChange: 'onChangeCheckbox',
                cols: 6,
            )
            addField(
                class: Checkbox,
                id: 'checkbox2',
                value: true,
                readonly: true,
                cols: 6,
            )
            addField(
                class: Checkbox,
                id: 'simplecheckbox',
                simple: true,
            )
            /*addField(
                    class: MultipleCheckbox,
                    id: 'multiple',
                    checkboxes: ['1', '2', '3', '4', '5'],
                    textPrefix: 'checkbox',
                    //simple: true,
            )*/
//            addField(
//                    class: Keypad,
//                    id: 'keypad',
//            )
            addField(
                class: Textarea,
                id: 'textarea',
                maxSize: 100,
                rows: 5,
            )

            addField(
                class: Label,
                id: 'label1',
                label: 'The label of a label',
            )
            addField(
                class: Label,
                id: 'label2',
                textAlign: TextAlign.END,
            )
            addField(
                class: Label,
                id: 'info',
                textAlign: TextAlign.CENTER,
                backgroundColor: '#eab676',
                displayLabel: false,
            )
            addField(
                class: Label,
                id: 'label3',
                textWrap: TextWrap.LINE_WRAP,
                tag: false,
            )
            addField(
                class: Label,
                id: 'paragraph',
                tag: false,
            )

            addField(
                class: Label,
                id: 'errorColor',
                textWrap: TextWrap.NO_WRAP,
                textColor: Color.DANGER_TEXT,
                backgroundColor: Color.DANGER_BACKGROUND,
                cols: 2,
            )
            addField(
                class: Label,
                id: 'warningColor',
                textWrap: TextWrap.NO_WRAP,
                textColor: Color.WARNING_TEXT,
                backgroundColor: Color.WARNING_BACKGROUND,
                cols: 2,
            )
            addField(
                class: Label,
                id: 'successColor',
                textWrap: TextWrap.NO_WRAP,
                textColor: Color.SUCCESS_TEXT,
                backgroundColor: Color.SUCCESS_BACKGROUND,
                cols: 2,
            )
            addField(
                class: Label,
                id: 'infoColor',
                textWrap: TextWrap.NO_WRAP,
                textColor: Color.INFO_TEXT,
                backgroundColor: Color.INFO_BACKGROUND,
                cols: 2,
            )
            addField(
                class: Label,
                id: 'disabledColor',
                textWrap: TextWrap.NO_WRAP,
                textColor: Color.DISABLED_TEXT,
                backgroundColor: mainBackgroundColor,
                cols: 4,
            )
        }

        c.form.controls.datefield.value = LocalDate.now()
        c.form.controls.timefield.value = LocalTime.now()
        c.form.controls.datetimefield.value = LocalDateTime.now()
        c.form.fields.label1Field.component.text = """
            [label.text] Lorem ipsum
                    dolor sit amet
        """
        c.form.fields.label2Field.component.text = """[label.text + TextAlign.END]"""
        c.form.fields.label3Field.component.text = """[label.text + TextWrap.LINE_WRAP]
            Lorem ipsum
            dolor sit amet"""
        c.form.fields.infoField.component.text = '[label.text + tag] Lorem ipsum dolor sit amet'
        c.form.fields.paragraphField.component.html = '<em>[label.html]</em> <strong>Lorem ipsum dolor sit amet</strong>, <u>consectetur adipisci elit</u>, <a href="#">sed eiusmod tempor incidunt ut labore et dolore magna aliqua</a>. Ut enim ad minim veniam, quis nostrum exercitationem ullam corporis suscipit laboriosam, nisi ut aliquid ex ea commodi consequatur. Quis aute iure reprehenderit in voluptate velit esse cillum dolore eu fugiat nulla pariatur. Excepteur sint obcaecat cupiditat non proident, sunt in culpa qui officia deserunt mollit anim id est laborum.'

        c.addComponent(Table, 'colorTable').with {
            columns = [
                'status',
                'textColor',
                'backgroundColor',
            ]
            rowActions = false
            body.eachRow { TableRow row, Map values ->
                row.textColor = values.textColor
                row.backgroundColor = values.backgroundColor
            }
            body = [
                [status: 'ERROR', textColor: Color.DANGER_TEXT, backgroundColor: Color.DANGER_BACKGROUND],
                [status: 'WARNING', textColor: Color.WARNING_TEXT, backgroundColor: Color.WARNING_BACKGROUND],
                [status: 'SUCCESS', textColor: Color.SUCCESS_TEXT, backgroundColor: Color.SUCCESS_BACKGROUND],
                [status: 'INFO', textColor: Color.INFO_TEXT, backgroundColor: Color.INFO_BACKGROUND],
                [status: 'DISABLED', textColor: Color.DISABLED_TEXT, backgroundColor: mainBackgroundColor],
            ]
        }

        c.addComponent(Table, 'table').with {
//            rowActions = false
            columns = [
                'company',
                'name',
                'picture',
                'address',
                'postcode',
                'salary',
                'distanceKm',
                'dateStart',
                'dateEnd',
                'active',
            ]
            actions.addAction(action: 'test1')
            actions.addAction(action: 'test2')
            actions.addAction(action: 'test3')
            actions.addAction(action: 'test4')
            actions.addAction(action: 'test5')
            actions.addAction(action: 'test6')
            body = personService.list(max: 10)
            paginate = personService.count()
        }

        display content: c, modal: modal, small: small, large: large, fullscreen: fullscreen, animate: animate, closeButton: closeButton
    }

    def onChangeCheckbox() {
        def t = createTransition()
        if (params.checkbox) {
            t.set('checkbox', 'text', message('form.checkbox.text', ['SELECTED']))
        } else {
            t.set('checkbox', 'text', message('form.checkbox.text', ['NOT SELECTED']))
        }
        display transition: t
    }

    def onConfirm() {
        println params
        display
    }

    def onPlacementImageClick() {
        display()
    }

    def increment() {
        def t = createTransition()
        Integer n = params.numberfield ?: 0
        n++
        t.setValue('numberfield', [value: n])
        display transition: t
    }

    def decrement() {
        def t = createTransition()
        Integer n = params.numberfield ?: 0
        if (n > 0) n--
        t.setValue('numberfield', [value: n])
        display transition: t
    }

    def decrementProgress() {
        BigDecimal value = params.progress as BigDecimal ?: 0.0
        BigDecimal newValue = (value - 10.0).max(0.0)
        def t = createTransition()
        t.setValue('progress', newValue)
        display transition: t
    }

    def incrementProgress() {
        BigDecimal value = params.progress as BigDecimal ?: 0.0
        BigDecimal newValue = (value + 10.0).min(140.0)
        def t = createTransition()
        t.setValue('progress', newValue)
        display transition: t
    }

    def onTogglePercentage() {
        Boolean percentageEnabled = !(params.percentageEnabled as Boolean)
        def t = createTransition()
        t.set('progress', 'percentage', percentageEnabled)
        t.set('percentage', 'badge', percentageEnabled ? 'on' : null)
        t.setValue('percentageEnabled', percentageEnabled)
        display transition: t
    }

    private double relativeLuminance(int red, int green, int blue) {
        return 0.2126d * linearize(red) + 0.7152d * linearize(green) + 0.0722d * linearize(blue)
    }

    private double linearize(int channel) {
        double value = channel / 255d
        return value <= 0.04045d ? value / 12.92d : Math.pow((value + 0.055d) / 1.055d, 2.4d)
    }
}
