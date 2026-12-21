# Events

Each `Component` can trigger one or more events. See [components](components.md) and [controls](controls.md) for the events supported by each component and control.

Event names are lowercase. You can configure an event directly when creating a component by using the `on<EventName>` property, where `<EventName>` is the capitalized event name.

```groovy
c.form.with {
    addField(
            class: Select,
            id: 'book',
            onChange: 'onChangeBook', // <1>
            submit: ['form'],
    )
}
```

`<1>` The `onChange` property binds the `change` event to the `onChangeBook` action.

To configure multiple events on the same component, get a reference to the component and call `on(...)` once for each event.

```groovy
c.form.with {
    def books = addField(
            class: Select,
            id: 'book',
    ).component // <1>

    books.with {
        on( // <2>
                event: 'load',
                action: 'onLoadBooks',
        )
        on( // <3>
                event: 'change',
                action: 'onChangeBook',
                submit: ['form'],
        )
    }
}
```

- `<1>` Reference the component held by the `FormField`, not the form field itself.
- `<2>` Configure the `load` event.
- `<3>` Configure the `change` event.

The following properties are available when configuring an event.

## Properties

| Name | Type | Default | Description |
| --- | --- | --- | --- |
| `controller` | `String` |  | The controller to redirect to. If `action` is not specified, the `index` action is displayed. |
| `action` | `String` |  | The action to redirect to. If `controller` is not specified and the event runs in the context of a web request, such as a user-triggered event, the current controller is used. If the event is configured outside a web request, such as from a job, `controller` is required. |
| `params` | `Map<String, Object>` |  | The parameters to pass when redirecting to a `controller` or `action`. |
| `submit` | `List<String>` |  | The list of components whose values must be submitted with the event. Each component defines the data structure for the values it contains. By default, Goowee submits the values of all controls contained in the component. |


# Transitions

A `Transition` is a set of instructions sent from the server to the browser to update the content currently displayed on the page.

Before setting a property or calling a client-side method, check [components](components.md#transition-api-by-component) or [controls](controls.md#transition-api-by-control) for the properties and methods exposed by the component or control you are updating. Use `t.setValue(id, value)` for a control's value, `t.set(id, property, value)` for a listed property, and `t.call(id, method, args)` for a listed method. The `id` can be a component ID or path.

For example, when the user selects a book from a list, the application can populate a text field with the selected book description. This kind of UI update is implemented with a transition.

> **NOTE:** See [controls](controls.md) and [components](components.md) for the events available on each component.

> **NOTE:** Events can also be triggered programmatically, for example from background jobs or server-side processes.

## Transition methods

These methods are available on the `Transition` object. Methods that take a component use its ID or path; client-side `call` methods and settable properties depend on the target component or control. Check [components](components.md#transition-api-by-component) and [controls](controls.md#transition-api-by-control) before calling them.

| Method | Description |
| --- | --- |
| `clear()` | Clears all commands and components added to the transition. |
| `addComponent(component)` | Adds an existing component to the transition. |
| `addComponent(clazz, id = null, args = [:])` | Creates a component, adds it to the transition, and returns it. |
| `addComponent(args)` | Creates a component from an argument map and adds it to the transition. |
| `redirect(args)` | Redirects to a URL or controller/action. |
| `renderContent(content)` | Renders page content. |
| `remove(component)` | Removes a component from the page. |
| `replace(component, newComponent)` | Replaces a component with another component added to the transition. |
| `append(parentComponent, newComponent)` | Appends a component under the specified parent. |
| `loading(show)` | Shows or hides the global loading indicator. |
| `delay(milliseconds)` | Pauses before running the following transition commands. |
| `trigger(component, event)` | Triggers an event on a component. |
| `call(component, method, args = [:])` | Calls a client-side method on a component. |
| `closeModal()` | Closes the open modal. |
| `setFocus(component)` | Gives focus to a component. |
| `scrollTo(component)` | Scrolls to a component. |
| `addCssClass(component, cssClass)` | Adds a CSS class to a component. |
| `removeCssClass(component, cssClass)` | Removes a CSS class from a component. |
| `setValue(component, value, trigger = true)` | Sets a control value and optionally triggers its change event. |
| `set(component, property, value, valueArgs = [], trigger = true)` | Sets a component property and optionally triggers its change event. |
| `infoMessage(msg, onClick = null)`<br>`infoMessage(msg, msgArgs, onClick = null)` | Displays an informational message, optionally with interpolation arguments and a click action. |
| `errorMessage(msg, onClick = null)`<br>`errorMessage(msg, msgArgs, onClick = null)` | Displays an error message, optionally with interpolation arguments and a click action. |
| `confirmMessage(msg, onClickConfirm)`<br>`confirmMessage(msg, msgArgs, onClickConfirm)` | Displays a confirmation message, optionally with interpolation arguments. |
| `optionsMessage(msg, onClickCancel, onClickConfirm)`<br>`optionsMessage(msg, msgArgs, onClickCancel, onClickConfirm)` | Displays a message with cancel and confirm actions, optionally with interpolation arguments. |

The examples below show how to create a transition in an event action.

`grails-app/controllers/ReadController.groovy`

```groovy
class ReadController implements ElementsController {

    BookService bookService

    def index() {
        def c = createContent(ContentForm)

        c.header.removeNextButton()

        c.form.with {
            addField(
                    class: Select,
                    id: 'book',
                    optionsFromRecordset: bookService.list(),
                    onChange: 'onChangeBook', // <1>
            )
            addField(
                    class: Textarea,
                    id: 'description',
            )
        }

        display content: c
    }

    def onChangeBook() {
        def t = createTransition() // <2>
        def book = bookService.get(params.book)

        if (book) {
            t.set('description', book.description) // <3>
            t.set('description', 'readonly', true) // <4>
        } else {
            t.set('description', null)
            t.set('description', 'readonly', false)
        }

        display transition: t
    }
}
```

- `<1>` Configure the `Select` field to execute `onChangeBook` when the `change` event occurs.
- `<2>` Create a new `Transition`.
- `<3>` Set the value of the `description` field.
- `<4>` Set the `Textarea` to `readonly`.


To complete the example, register a pretty printer for book records and configure the `Select` control to use it when displaying the available items.

`grails-app/init/BootStrap.groovy`

```groovy
class BootStrap {

    ServletContext servletContext
    GooweeApplication gooweeApplication

    def init = {

        gooweeApplication.onInit {
            registerPrettyPrinter('BOOK', '${it.title} - ${it.author}') // <1>
        }

    }
}
```

`<1>` Register a `BOOK` pretty printer that displays each book by title and author. The `it` variable refers to the current book record, which is a `Map` in this example.

`grails-app/controllers/ReadController.groovy`

```groovy
class ReadController implements ElementsController {
    ...

        addField(
                class: Select,
                id: 'book',
                optionsFromRecordset: bookService.list(),
                prettyPrinter: 'BOOK', // <1>
                onChange: 'onChangeBook',
        )

    ...
}
```

`<1>` Configure the `Select` control to use the `BOOK` pretty printer.


## display()

The `display` method is one of the main features of _Goowee_. It renders the GUI on the server and sends it to the browser.

You can call `display` with one or more of the following parameters.

| Name           | Type | Default | Description |
|----------------| --- | --- |-------------|
| `controller`   | `String` |  | The controller to redirect to. If `action` is not specified, the `index` action is displayed. |
| `action`       | `String` |  | The action to redirect to. If `controller` is not specified, the current controller is used. |
| `params`       | `Map<String, Object>` |  | The parameters to pass when redirecting to a `controller` or `action`. |
| `content`      | `PageContent` |  | The content to display. See [contents](contents.md). |
| `transition`   | `Transition` |  | The transition to display. See [transitions](#transitions). |
| `modal`        | `Boolean` |  | Whether to display the content in a modal dialog. |
| `small`        | `Boolean` |  | When `modal` is enabled, displays a tighter dialog. |
| `large`        | `Boolean` |  | When `modal` is enabled, displays a wider dialog. |
| `fullscreen`   | `Boolean` |  | When `modal` is enabled, makes the dialog fill the browser window. |
| `closeButton`  | `Boolean` | `true` | When `modal` is enabled, displays a close button in the top-left corner so the user can close the dialog and cancel the operation. |
| `errors`       | `org.springframework.validation.Errors` |  | Validation errors to display. |
| `errorMessage` | `String` |  | An error message to display to the user. |
| `exception`    | `Exception` |  | An exception to display to the user. |
| `message`      | `String` |  | A message to display to the user. |
