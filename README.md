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

## Features

- **Feeds:** Home, Popular, All, subreddits, custom feeds, saved posts and user profiles, with every
  Reddit sort and time range. Each feed remembers its layout.
- **Posts and comments:** threaded, collapsible comments with Reddit markdown, spoilers, inline
  images and GIFs, "load more" and "continue this thread". Swipe a comment to upvote or reply.
- **Media:** a zoomable image viewer, galleries, Reddit videos (HLS/DASH) and GIFs, imgur, RedGifs
  and Streamable. Downloads keep their sound. Link posts open in the app that owns them (YouTube…).
- **Interactions:** vote, save, hide, report; reply, edit and delete; submit text, link and image
  posts with flair; inbox and private messages.
- **Reddit links open in Filum:** reddit.com, redd.it, v.redd.it, i.redd.it and RedGifs links from
  other apps.
- **Look and feel:** dynamic colour, a pure-black option, and cards that take their colours from
  their images. Tablets and foldables show the list and the post side by side.

## Screenshots

The screenshots use made-up posts, people and drawings, so they show no one's content.

| Cards | Gallery | List |
|:-:|:-:|:-:|
| <img src="docs/screenshots/feed-card-light.png" width="260" alt="Card feed, light theme"> | <img src="docs/screenshots/feed-gallery-dark.png" width="260" alt="Gallery feed, dark theme"> | <img src="docs/screenshots/feed-list-dark.png" width="260" alt="List feed, dark theme"> |
| **Comments** | **Media viewer** | **Subreddit** |
| <img src="docs/screenshots/post-comments-light.png" width="260" alt="Post with threaded comments"> | <img src="docs/screenshots/media-viewer-dark.png" width="260" alt="Gallery image in the media viewer"> | <img src="docs/screenshots/subreddit-top-light.png" width="260" alt="Subreddit with its header"> |
| **Navigation drawer** | **Settings** | **About** |
| <img src="docs/screenshots/drawer-light.png" width="260" alt="Navigation drawer"> | <img src="docs/screenshots/settings-dark.png" width="260" alt="Settings, dark theme"> | <img src="docs/screenshots/about-light.png" width="260" alt="About screen"> |

<img src="docs/screenshots/feed-card-tablet-light.png" width="800" alt="Card feed on a tablet">

## Install

Download the APK from the [latest release](https://github.com/ricardo-duarte-av/filum/releases/latest),
or the rolling [nightly](https://github.com/ricardo-duarte-av/filum/releases/tag/nightly) built from
every push to `main`. Both are signed with the same key, so a newer build of either installs over
the one you have without uninstalling.

Want your own Reddit app built in, so there's no setup? See [Build your own](#build-your-own).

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

## Build your own

Releases and nightlies from this repo carry no Reddit credentials. They work for anyone: Filum asks
for your own Reddit app on first launch (see above).

If you'd rather skip that step, you can build your own Filum with your app baked in. The
*personal build* that runs in this repo carries the maintainer's own script app. Reddit only lets a
script app's developers log in with it, and its zip password isn't shared, so it's of no use to
anyone else. Build yours in your own copy of the repo instead. It takes a few minutes, all on
GitHub; you need no Android tools.

1. **Create a Reddit app.** At <https://www.reddit.com/prefs/apps>, create a **script** app with
   the redirect URI `pt.aguiarvieira.filum://oauth`. You're its developer, so your account can log
   in with it. Note its client ID (under the app's name) and its secret.
2. **Make your own copy of this repo.** Either way works; a private copy is the more private one.
   - **Private copy (recommended).** GitHub doesn't let a fork of a public repo be private, so
     create an empty **private** repository (say `filum-private`), then run:

     ```sh
     git clone --bare https://github.com/ricardo-duarte-av/filum.git
     cd filum.git
     git push --mirror https://github.com/YOUR-NAME/filum-private.git
     ```

     Only you can see its workflow runs and downloads.
   - **Fork.** Press **Fork** at the top of this page. A fork is public: anyone can see that your
     builds ran and download the zip, but not open it without your password, and your secrets are
     never shown.
3. **Turn on Actions.** In a fork, open the **Actions** tab and enable workflows. A private copy
   has them on already.
4. **Add your secrets.** In your copy: **Settings → Secrets and variables → Actions → New repository
   secret**, one at a time:

   | Secret | Value |
   | --- | --- |
   | `REDDIT_CLIENT_ID` | your app's client ID |
   | `REDDIT_CLIENT_SECRET` | your app's secret |
   | `APK_PASSWORD` | a password for the zip: make it long and random, for example from `openssl rand -base64 24` |

   Put these values only in secrets. Never put them in a file, a commit or a workflow input,
   which are public in a fork.
5. **Run the build.** **Actions → Personal build → Run workflow.** When it finishes, download
   **filum-personal** from the run's **Artifacts** (it's kept for 14 days). Unzip it with your
   password (most Android file managers can) and install the APK.

**Updates.** Every push to your copy's `main` builds a new personal APK. In a fork, press
**Sync fork**. In a private copy, pull from this repo and push:

```sh
git pull https://github.com/ricardo-duarte-av/filum.git main
git push
```

**Signing key (optional, recommended).** Android installs an update only over an app signed with
the same key. Without a key in your secrets, each build gets a new throwaway one, so you must
uninstall before installing the next build, and log in again. To keep one key, create it once:

```sh
keytool -genkeypair -keystore filum.p12 -storetype PKCS12 -alias filum \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Filum"
base64 -w0 filum.p12 > filum.p12.b64
```

Then add three more secrets: `FILUM_KEYSTORE_BASE64` (the contents of `filum.p12.b64`),
`FILUM_KEYSTORE_PASSWORD` (the password keytool asked for) and `FILUM_KEY_ALIAS` (`filum`). Keep
`filum.p12` and its password somewhere safe, outside the repo. Your build has the same package name
as the official Filum but a different key, so uninstall the official one before installing yours.

**How safe is the zip?** It's encrypted with AES-256, so it's as strong as its password: a long,
random one is safe. The workflow never runs for pull requests and never saves build caches, so your
credentials stay in the secrets and the encrypted APK. Builds from this repo's releases and
nightlies stay credential-free.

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
- **Personal build** (`.github/workflows/personal.yml`): a release APK with a Reddit client baked
  in, delivered as an encrypted zip. Meant for your own copy of the repo: see
  [Build your own](#build-your-own).

Signing secrets: `FILUM_KEYSTORE_BASE64`, `FILUM_KEYSTORE_PASSWORD`, `FILUM_KEY_ALIAS`.

Local builds are not required: CI is the compile check.

## License

GPL-3.0, see [LICENSE](LICENSE).
