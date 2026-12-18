# cartogenesis.com

Everything the website is, apart from the application itself:

```
site/
  index.html    the description page, served at /
  app/
    index.html  the loading shell, served at /app/ — see "What the shell depends on"
  fonts/        the page's five typefaces as WOFF2, and the script that cuts them — see below
  _headers      Cloudflare Pages response headers
  _redirects    Cloudflare Pages redirects
```

That is the whole of it: two pages, the page's typefaces and two host files. Four things the site serves are *not* in
here, because keeping a second copy of any of them is how a copy goes stale:

- **The browser preview**, under `app/`: a stored copy of the browser application, which is no
  longer built or developed. It is `web-frozen.zip` on the GitHub release `web-frozen`, unpacked
  at assembly time with this folder laid over it; see "Assembling it".
- **The typefaces' licences**, copied into `fonts/` from `ui/licences`, which is where the
  application keeps them.
- **Every picture**, under `img/`. There are no image files in this folder at all. They are
  rendered from the engine at assembly time by `:desktop:renderSiteImagery` — seed 42 at 2048
  with the page's settings (62% ocean, 14 plates, 12 realms), cut to fixed windows, and the opening's band and link preview from seed 1,
  whose rows hold fewer straight runs — so a release that changes what a coastline looks
  like changes the coastline the page shows. See `SiteImagery.kt` for the seed, the windows and
  how to pick a new one.
- **Any version number or file size.** The download cards link each file to `/releases/latest`,
  and the page's script asks GitHub's API for the latest release once a visit and turns each link
  into the file itself with its size; if the API refuses or fails, the links stay as they are.

The typefaces themselves are here, under `fonts/`, as WOFF2: the five faces the page sets its type
in, cut from the application's own TrueType files in `ui/src/commonMain/composeResources/font` to
the characters the nine pages use, in capitals and small letters both, since the style sheet sets
some labels in capitals. As TrueType the five are 1,093,056 bytes, which was most of
what the page fetched as it loaded; cut and compressed they are 148,604. `fonts/build_web_fonts.py`
makes them (it needs `pip install fonttools brotli`) and writes `fonts/faces.json`, the record of
which application file each was cut from and which characters it keeps; neither of those two is
published. `SiteFontsTest`, in the ordinary `:desktop:test` tier, fails when an application face
changes and the script has not been run again, and when the page or the roadmap uses a character a
subset dropped, so the page still cannot drift on to a different cut of Spectral than the app's.
(The sixth bundled face, Plex Mono bold, is not cut: the page never asks for it.)

The two IBM Plex faces are published as Cartogenesis Sans and Cartogenesis Mono. A subset is a
Modified Version under the SIL Open Font License, and IBM Plex reserves the name "Plex", which a
Modified Version may not carry without IBM's written permission. Spectral reserves no name and keeps
its own.

## Assembling it

```bash
gh release download web-frozen --pattern web-frozen.zip --dir build/web-frozen   # once
./gradlew :desktop:assembleSite
```

That runs `:desktop:renderSiteImagery`, checks the stored application's SHA-256, then syncs
`desktop/build/site` to the stored application's `app/` with this folder laid over it, plus the
faces' licenses and the figures, which is the tree a host serves:

- **`Sync`, not a copy.** The two `.wasm` filenames carry content hashes, and a tree that is only
  ever added to keeps every orphan and publishes all of them.
- **The stored application is checked.** Its SHA-256 is written in `desktop/build.gradle.kts`, so a
  replaced release asset or a download cut short stops the assembly. `-PfrozenWebApp=<path>` names
  another copy of the zip.
- **`site/app/index.html` is the shell.** The stored zip carries no `index.html` of its own.
- **The loader is stamped.** `site/app/index.html` asks for `cartogenesis.js?v=__STAMP__`; assembly
  replaces the placeholder with the short commit. The replacement is scoped to that one `src`
  attribute, so writing the placeholder anywhere else in the file leaves it unreplaced — and the
  build fails rather than shipping it.

Why the stamp exists at all: the `.wasm` files are content-hashed and can be cached for a year, but
the loader is always `cartogenesis.js`. Without a fresh query string per deploy, a returning
visitor's cached loader asks for a wasm hash the deploy has just replaced — a 404 and a dead app
rather than a stale one. That is not a theory; it happened on the v1.0.1 deploy of the earlier host.
`_headers` therefore caches the loader immutably *and* `/app/index.html` not at all: a visitor
always reads a current shell, so always asks for a current loader, and an old cached shell can only
ask for the old loader, which is still there under its old query.

## The guard

```bash
./gradlew :desktop:siteTest
```

Assembles the site and then runs `SiteAssemblyTest` over the tree that would be uploaded: two
`.wasm` files and no third left behind, exactly one of them the application, the six fonts the app
bundles and the five the page sets its type in, no source map, a loader stamp that is a commit
rather than the placeholder, `_headers` and `_redirects` present, every figure the page shows
rendered at the size the page reserves for it, no request to a font host, and no link to any site
but this project's (ground rule 10). For the living figures it holds the six steps to one window
and one scale, the slider's thirteen styles to one window with only two asked for as the page loads,
the band the opening drifts, at both its sizes, to joining itself end to end and beginning at the
link preview's window, the page's release lookup, run in Node against the list of files a release
carries and against a malformed answer, a missing file, a refusal and a failure, and the bytes the
page fetches as it loads to a stated ceiling. For the second set it holds the data frame's layers to
one ground and to being the application's own views taken apart, the lens's full-size world to
being fetched only when the lens is used and to its stated weight, the relief's heights
(`img/relief-heights.png`, the one figure that is not a WebP) to the patch and to the scale the
page reads them at, and every world in the seed reel to the application's own link to it. The
structured data for search is held to the page's own statements: every address in it one the page
links, its licence the repository's LICENSE. And some of it is measured in a browser: a headless
Chrome, which the guard starts itself, finds where Chrome is installed (or where
`CARTOGENESIS_CHROME` points) and drives over the DevTools protocol, lays the page out at every
width from a 360 phone to a 3440 monitor and holds nothing on it to running past the screen or out
of its box, at rest, with each download card open and with scripts off; and, under touch at 360,
390 and 768, holds a lens pressed at the map's centre, corners and edges to standing whole on the
screen and clear of the finger, and a swipe over it to scrolling the page while a held finger does
not. A machine without Chrome fails those three by name rather than passing them unmeasured;
the deploy's runner image carries Chrome. It is deliberately excluded from `:desktop:test`, which
has no reason to render the site's figures and would otherwise be judging whatever an earlier run
left behind.

## What the shell depends on

`site/app/index.html` reaches into the application for two names, and breaking either one fails
*silently* — the app still works and the page around it never finds out:

- **`composeTarget`** — the div Compose mounts into. `VIEWPORT_ID` in
  the browser module's `Main.kt`, as it stood at 8198db27.
- **`#loading`** — an invisible, zero-size div that exists only so `hideLoadingMessage()` in
  `Browser.kt` can remove it. Its removal is the shell's "the app is ready" signal.

The second one is not laziness. Compose attaches a **shadow root** to the viewport div and puts the
canvas inside it, so from the page `document.querySelector('canvas')` is null, the div reports no
children, and a MutationObserver on it never fires — all while a canvas is alive and generating a
world. There is no other exact readiness signal from outside that shadow root.

`SiteAssemblyTest` pins both names in the deployed page, and reads `composeTarget` out of the stored
application's wasm.

## Deploying

`.github/workflows/site.yml` does it: on any pushed `v*` tag, or by hand from the Actions tab
(`workflow_dispatch`, with an optional `ref` so any branch or tag can be published). It assembles the
site, runs the guard, and uploads `desktop/build/site` to the Cloudflare Pages project `cartogenesis`
with `cloudflare/wrangler-action@v3`. Two repository secrets:

| Secret | What it is |
|---|---|
| `CLOUDFLARE_API_TOKEN` | An API token with the **Cloudflare Pages: Edit** permission |
| `CLOUDFLARE_ACCOUNT_ID` | The account id from the Cloudflare dashboard URL |

The workflow reads the project's **production branch** from the Pages API before uploading, rather
than assuming `main`. This matters: a custom domain serves the project's production deployment, and
a deployment counts as production only if its branch name matches the project's production branch.
A Direct Upload project keeps whatever branch name it was created with, so uploading under a guessed
name would quietly produce a preview deployment that cartogenesis.com never shows. If the project
does not exist at all the workflow creates it with `--production-branch=main` and says so.

The concurrency group is `site` with cancelling off, so two tags cut in quick succession queue
instead of racing to upload.

**The custom domain is attached by hand, once**, in the Cloudflare dashboard: Workers & Pages →
`cartogenesis` → Custom domains → Set up a domain → `cartogenesis.com` (and `www.cartogenesis.com`
if wanted). Cloudflare adds the DNS records itself when the domain is on the same account. Nothing
in this repository configures it, and nothing here needs to change if it moves.

### By hand, if Actions is down

Assemble locally, then upload with wrangler. The two secrets are passed as environment variables;
wrangler reads them from there and never wants them on the command line:

```bash
./gradlew :desktop:siteTest                       # assembles, and checks what it assembled

export CLOUDFLARE_API_TOKEN=...                   # the same token as the repository secret
export CLOUDFLARE_ACCOUNT_ID=...
npx wrangler pages project list                   # confirm the production branch of `cartogenesis`
npx wrangler pages deploy desktop/build/site \
  --project-name=cartogenesis \
  --branch=<that production branch> \
  --commit-dirty=true
```

Deploying to any other branch name produces a preview URL rather than the live site. On Windows the
exports are `$env:CLOUDFLARE_API_TOKEN = '...'`.

## Worth checking on the first deploy

`_headers` uses `/app/*.wasm` and `/app/*.js`. Cloudflare documents a single greedy `*` anywhere in
a pattern but has no documented example of a splat followed by a file extension, so confirm the
headers actually arrive:

```bash
curl -sI https://cartogenesis.com/app/<hash>.wasm | grep -i -E 'cache-control|content-type|content-encoding'
curl -sI https://cartogenesis.com/app/index.html  | grep -i cache-control
```

The first should say `public, max-age=31536000, immutable` and `application/wasm`; the second
`no-cache`. If the wildcard turns out not to match, widen it to `/app/*` and give `/app/index.html`
its own rule — but note that Pages *joins* duplicate headers with a comma rather than letting the
later rule win, so the two rules must not both set `Cache-Control`.

## Language pages

The landing page is assembled in English at `/` and in simplified Chinese, Hindi,
Spanish, Arabic, French, Bengali, Portuguese, and Russian under their language
codes. `site/index.html` is the single template, and `site/i18n/*.json` contains
the text, roadmap translations, and glossaries. Kotlin assembly validates every
catalog, writes the pages, strips translation markers, and sets canonical URLs,
search alternates, structured data, and localized dynamic labels. The browser
application remains English. See `i18n/README.md` for the editing workflow.

The native language links use self-hosted Noto subsets in addition to the shared
Spectral and renamed Plex faces. `fonts/faces.json` specifies their sources and
records generated hashes and character coverage. Raw Noto files are local build
inputs under `fonts/sources/`; only WOFF2 files and license texts are published.
