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
| **M5** | Interactions | Vote, save, hide, report; reply/edit/delete with a markdown composer; submit text/link posts with flair; open reddit.com / redd.it / v.redd.it / redgifs links from other apps |
| **M6** | Navigation & discovery | Navigation drawer (feeds, inbox with unread badge, profile, saved, filterable subscriptions, custom feeds), subreddit header with Join/Leave, search (posts, communities, people), user profiles (posts, comments, saved, upvoted, hidden), inbox & private messages, multireddits, image posts, open reddit.com/u/ links |
| **M7** | Polish & release | Settings, multiple accounts, adaptive list-detail layouts (tablets/foldables), Room offline cache, accessibility pass, baseline profiles, release notes |

## Reddit API setup

Filum talks to `https://oauth.reddit.com` with OAuth2.

No credentials ship in the APK. On first launch Filum asks for your own Reddit app:

1. At <https://www.reddit.com/prefs/apps> create (or reuse) an app and set its redirect URI to
   `pt.aguiarvieira.filum://oauth`. An **installed app** needs only the client ID; a **script** or
   **web app** also needs its secret (script apps only let their developers log in).
2. Enter the client ID (and secret, if any) in Filum. They are verified against Reddit and stored
   encrypted with an Android Keystore key. You can change them later from the account screen.

### Opening Reddit links in Filum

Filum registers for `reddit.com` (posts, subreddits, galleries, share links), `redd.it`,
`v.redd.it`, `i.redd.it` and `redgifs.com/watch` links. Android only lets an app verify domains it
owns, so these links keep opening in the browser until you allow them: **Account → Open Reddit
links in Filum** (or Settings → Apps → Filum → Open by default → Add link) and tick every domain.

## CI

- **Build** (`.github/workflows/build.yml`): runs on every push and PR, and assembles signed release
  and debug APKs (uploaded as artifacts). On a `v*` tag it also creates a GitHub Release with the
  APK and runs the screenshot workflow.
- **Nightly**: every push to `main` also refreshes the rolling **`nightly`** pre-release with that
  commit's signed release APK (`nightly-<date>-<sha>`), with the commits since the previous nightly as
  notes. Install it over the previous one to test real release builds (R8, signing).
- **Screenshots** (`.github/workflows/screenshots.yml`): Roborazzi JVM screenshots from fixed sample
  data, every layout in light and dark. Manual (`workflow_dispatch`) or called by tagged builds.
  Screenshots are attached to the release.

Signing secrets: `FILUM_KEYSTORE_BASE64`, `FILUM_KEYSTORE_PASSWORD`, `FILUM_KEY_ALIAS`.

Local builds are not required: CI is the compile check.

## License

GPL-3.0, see [LICENSE](LICENSE).
