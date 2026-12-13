# Air

Attach the Go debugger to a local process managed by Air and reattach when Air starts a new child process.

## Install

Use GoLand or IntelliJ IDEA with the [Go plugin](https://plugins.jetbrains.com/plugin/9568-go) enabled. The minimum IDE build is 251 (2025.1). The build targets GoLand 2025.1.3.

Install from disk even if Marketplace search returns no results.

1. Download the `air-plugin-<version>.zip` **release asset** from [Releases](https://github.com/xiantang/air-plugin/releases) if available. GitHub's **Source code** archives cannot be installed. If there is no release asset, build from source below or download the `air-plugin` artifact from a successful [Build run](https://github.com/xiantang/air-plugin/actions/workflows/build.yml). Extract the GitHub Actions wrapper archive once to get the plugin ZIP.
2. Open **Settings → Plugins → ⚙ → Install Plugin from Disk** and choose the intact plugin ZIP.
3. Restart if prompted. Check that **Air** and **Go** are enabled under **Installed**.

## Use

Start your Go application with an Air setup that exposes the status API at `http://localhost:6788`. The plugin requires this API in addition to file watching. Check it with `curl http://localhost:6788`.

- GET must return JSON such as `{"state":"running","pid":123}`, where the PID is the parent of the Go process.
- POST acknowledges an attachment and must return status JSON. A `dead` state stops monitoring.

Choose **Run → Attach to Air**. The plugin checks every two seconds for a debuggable child. Choose **Run → Stop Monitoring Air** to stop monitoring. If attachment fails, check that the child appears in the IDE's **Attach to Process** dialog.

## Build from source

Set `JAVA_HOME` to a JDK 21 installation. The Gradle wrapper downloads GoLand and its bundled Go plugin on the first build.

```sh
./gradlew check buildPlugin verifyPluginStructure
```

On Windows use `gradlew.bat`. Install the ZIP from `build/distributions/`.

## Release

Update `pluginVersion` in `gradle.properties` before tagging. Publishing a GitHub release triggers the release workflow, which builds and attaches the installable ZIP. For Marketplace distribution, submit the first ZIP through the [JetBrains Marketplace developer portal](https://plugins.jetbrains.com/developers). Configure the repository secret `PUBLISH_TOKEN` for subsequent stable releases.
