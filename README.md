# Filum

A Reddit client for Android, written in Kotlin with Jetpack Compose and designed around
**Material 3 Expressive**.

- App id: `pt.aguiarvieira.filum`
- minSdk 31 (Android 12) · targetSdk 37
- Bleeding-edge stack: AGP 9.7 alpha, Kotlin 2.5.20, Compose BOM alpha (Material 3 1.6 alpha), Navigation 3

## Design principles

- **Material 3 Expressive everywhere**: `MaterialExpressiveTheme`, dynamic color, emphasized type,
  expressive components (flexible app bars, connected button groups, floating toolbars, loading indicator).
- **Physics-based motion**: `MotionScheme.expressive()` springs drive every animation. Spatial springs
  overshoot slightly, effects springs are critically damped, and springs carry velocity, so motion is
  interruptible.
- **Transitions are a first-class feature**:
  - Material *horizontal shared axis* between hierarchical destinations.
  - *Container transforms* (shared bounds) when a surface opens into a screen: post card → post,
    thumbnail → media viewer, subreddit/user chip → page.
  - **Predictive back** on every destination (`enableOnBackInvokedCallback`). The shared-axis gesture
    matches the system (scale, edge pivot, scrim). Container transforms are scrubbed back towards their
    origin as the user swipes.
- Three feed layouts: **List**, **Card** and **Gallery**, switchable per feed.

## Roadmap

| # | Milestone | Scope |
|---|-----------|-------|
| **M0** | Foundation | Gradle/version catalog, Expressive theme, Nav3 shell with shared axis + container transform + predictive back, List/Card/Gallery on sample data, signed CI builds, screenshot CI |
| **M1** | API core & auth | Ktor + kotlinx.serialization models for Reddit things (`t1` comment, `t3` link, `t5` subreddit, `more`, Listing), OAuth2 installed-app flow via Custom Tabs, app-only (logged-out) tokens, token refresh, encrypted token storage, rate-limit awareness (`X-Ratelimit-*`), user-supplied client-ID override |
| **M2** | Feeds | Home / Popular / All / subreddit feeds with Paging 3, sort + time filters, per-feed layout memory, Coil 3 previews (Reddit `preview` resolutions), NSFW & spoiler blur, pull-to-refresh |
| **M3** | Post & comments | Threaded, collapsible comments, Reddit markdown rendering, "load more" / "continue this thread", comment sorts, OP/mod/admin highlights |
| **M4** | Media | Zoomable image viewer with shared element entry, Reddit galleries, v.redd.it (DASH/HLS) + GIFs via Media3, imgur/redgifs/streamable resolution, download & share |
| **M5** | Interactions | Vote, save, hide, report; reply/edit/delete; submit text/link/image posts; flair selection |
| **M6** | Navigation & discovery | Subscriptions drawer / rail, search (posts, subreddits, users), user profiles, inbox & messages, multireddits, deep links (`reddit.com` / `redd.it`) |
| **M7** | Polish & release | Settings, multiple accounts, adaptive list-detail layouts (tablets/foldables), Room offline cache, accessibility pass, baseline profiles, release notes |

## Reddit API setup

Filum talks to `https://oauth.reddit.com` with OAuth2.

1. At <https://www.reddit.com/prefs/apps> create an app of type **installed app** and set the
   redirect URI to `pt.aguiarvieira.filum://oauth`.
2. Store its client ID as the repository secret `REDDIT_CLIENT_ID`. CI bakes it into the build.
3. Users can override the client ID in Settings with their own installed-app ID.

## CI

- **Build** (`.github/workflows/build.yml`): runs on every push and PR, and assembles signed release
  and debug APKs (uploaded as artifacts). On a `v*` tag it also creates a GitHub Release with the
  APK and runs the screenshot workflow.
- **Nightly** (`.github/workflows/nightly.yml`): every night at 03:30 UTC it builds a signed release
  APK of `main` and publishes it to the rolling **`nightly`** pre-release, with the commits since the
  previous nightly as notes. It skips the run when `main` hasn't moved. It can also be run by hand,
  with an option to force a build.
- **Screenshots** (`.github/workflows/screenshots.yml`): Roborazzi JVM screenshots from fixed sample
  data, every layout in light and dark. Manual (`workflow_dispatch`) or called by tagged builds.
  Screenshots are attached to the release.

Signing secrets: `FILUM_KEYSTORE_BASE64`, `FILUM_KEYSTORE_PASSWORD`, `FILUM_KEY_ALIAS`.

Local builds are not required: CI is the compile check.

## License

GPL-3.0, see [LICENSE](LICENSE).
