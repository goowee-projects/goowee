# Build Enterprise Applications with AI or traditional coding

Ask <a href="https://github.com/goowee-projects/goowee-developer" target="_blank" rel="noopener noreferrer">Goowee Developer</a> to build your app, or use the <a href="https://www.goowee.org/docs/index.html" target="_blank" rel="noopener noreferrer">Goowee API</a> yourself with <a href="https://groovy-lang.org/" target="_blank" rel="noopener noreferrer">Apache Groovy</a>. <a href="https://www.goowee.org" target="_blank" rel="noopener noreferrer">Goowee</a> is an <a href="https://grails.apache.org/" target="_blank" rel="noopener noreferrer">Apache Grails</a> plugin.

It provides a consistent, responsive interface, authentication, multi-tenancy, and internationalization. Deploy on your own infrastructure or in the cloud.

## Quick start

Requires **Java 21 or later**. Install a [Java Development Kit](https://adoptium.net/temurin/releases/?version=21), then use [Grails Forge](https://grails.apache.org/start/) to generate a **Grails 8 Web Application** with Java 21 or later.

1. Download [Goowee Developer](https://github.com/goowee-projects/goowee-developer/archive/refs/heads/main.zip) and copy its `.agents` folder into your application’s root directory.
2. Open the project in your coding agent and prompt it to build a Goowee app, for example: `Build a Goowee application, a bookstore for Books and Authors.` Then describe the features you want.
3. Start the application and open [http://localhost:8080](http://localhost:8080):

   ```sh
   # Linux / macOS
   ./gradlew bootRun
   ```

   ```bat
   :: Windows
   gradlew.bat bootRun
   ```

For traditional coding, download the [Goowee Application Template](https://github.com/goowee-projects/goowee-app-template) to run a working app and explore its code.

## Documentation

Read the [Goowee documentation](https://www.goowee.org/docs/index.html) for the API and setup details.

## License

Goowee is open-source software released under the <a href="https://www.apache.org/licenses/LICENSE-2.0" target="_blank" rel="noopener noreferrer">Apache License, Version 2.0</a>.
