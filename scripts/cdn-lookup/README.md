# CDN lookup

`cdn-lookup` generates pinned CDN URLs for npm packages installed in the current
project. Build and install the verified tarball locally from the Coupling checkout:

```sh
./gradlew :scripts:cdn-lookup:packedExecutableSmokeTest
```

In the consuming npm project, install the tarball and pass the names of dependencies
already installed there:

```sh
npm install /path/to/Coupling/scripts/cdn-lookup/build/distributions/cdn-lookup.tgz
npx cdn-lookup --help
npx cdn-lookup --version
npx cdn-lookup --provider esm.sh --output json react
```

For React 19.3.1 the last command prints
`{"urls":{"react":"https://esm.sh/react@19.3.1"}}` to stdout. Import subpaths
such as `react-dom/client` are supported. Missing dependencies and invalid
configuration or provider names produce diagnostics on stderr.

The CLI reads `.cdn-lookup.json` if present. Pass `--config path/to/file.json`
to select another file. Name the imports on the command line even when they
appear in the configuration:

```json
{
  "profiles": {
    "react-consumer": {"dependencies": ["react"], "external": ["react"]}
  },
  "imports": {
    "react-dom/client": {"profile": "react-consumer"}
  }
}
```

With React and React DOM installed, run
`npx cdn-lookup --config ./cdn-settings.json react-dom/client` to use that
profile. An import's `query.dependencies` or `query.external` can override
the corresponding profile list when nonempty. Coupling also uses `global` on
import entries for Vite.

The available provider is `esm.sh` and it is the default. To add a provider,
implement `CdnProvider.urlFor`, register it by name in `CdnProvider.kt`, and
add tests for how it translates the import, version, dependencies, and
externals in `CdnProviderRequest` into a URL.

To verify a release candidate without uploading it, run
`./gradlew :scripts:cdn-lookup:dryRunCdnLookupPublication -Pversion=1.2.3`.
The task installs and checks the same tarball that npm receives in dry-run mode.
