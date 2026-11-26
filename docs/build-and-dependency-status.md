# Build and dependency status

Updated 2026-11-17.

## Production bundle

The production build uses Rolldown code-splitting to keep the application code separate from the MapLibre renderer. `index.html` loads only the 49.97 kB app bootstrap (16.11 kB gzip); after Java graph and visual-context metadata are ready, the app dynamically imports the 31.43 kB map view (7.95 kB gzip) and its renderer. The initial HTML does not preload the renderer JS or CSS. The renderer chunk is 1,078.27 kB (292.67 kB gzip). MapLibre publishes its renderer as one ESM distribution file, so it cannot be split further at package-module boundaries without changing the renderer. `chunkSizeWarningLimit` is set to 1,200 kB to cover that upstream file; the app bootstrap remains well below Vite's default threshold. The build completed without a chunk-size warning.

## npm audit

The full development dependency tree has four high-severity audit entries, all caused by one underlying issue: `picomatch <=4.0.7` ReDoS (GHSA-fc5q-39xc-vjpf / CVE-2026-112366). The duplicate entries are reported through `fdir`, `tinyglobby`, and Vite; they are not four distinct vulnerabilities. The package is pulled only through the Vite development/build toolchain and is not included in the production dependency set.

As of this update, the [GitHub advisory](https://github.com/advisories/GHSA-fc5q-39xc-vjpf) lists no patched version. npm proposes Vite 6.2.7 as an automatic breaking-change downgrade, but that is outside the [Vite-supported release lines](https://vite.dev/releases), so it is not applied. Vite is updated to 8.3.8, the latest patch on the supported current line at the time of this update. The Vite server is explicitly bound to `127.0.0.1` in both config and the npm script, and `npm audit --omit=dev --audit-level=high` reports zero production vulnerabilities.

This is a documented upstream advisory, not a patched dependency. Re-run `npm audit` after a fixed `picomatch` release and update the toolchain then. Do not use `npm audit fix --force` until the proposed Vite version is in a supported release line and the frontend build and browser checks pass.

## Java test toolchain

The project now includes the official Maven Wrapper scripts, pinned to Apache Maven 3.10.1 with a verified distribution SHA-256. Use `mvnw.cmd test` on Windows or `./mvnw test` on Unix-like systems; a global Maven installation is no longer required.

## Verification on 2026-11-17

- `npm run build`: passed; no chunk-size warning.
- `npm audit --omit=dev --audit-level=high`: passed; zero production findings.
- `npm audit --audit-level=high`: reports the single unpatched upstream `picomatch` advisory through four dependency paths.
- `mvnw.cmd test`: passed; 34 tests, zero failures, zero errors, zero skipped.
- Playwright against the production app on `127.0.0.1:7070` and the restarted Vite 8.3.8 dev server on `127.0.0.1:5173`: route loaded from Java, OSM/context assets and both route requests returned HTTP 200, and fresh browser contexts reported zero console errors.
- Production browser capture: [`docs/evidence/build-check-1280x720.png`](evidence/build-check-1280x720.png).
