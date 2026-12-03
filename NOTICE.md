# Third-Party Notices

LionLibrary is built with the following open-source libraries and services.
This file lists their licenses and required attributions. LionLibrary's own
source code is licensed separately — see [LICENSE](./LICENSE).

## Metadata & Data Sources

**TMDB (The Movie Database)**
This product uses the TMDB API but is not endorsed or certified by TMDB.
API terms: https://www.themoviedb.org/documentation/api/terms-of-use

**Letterboxd** — movie ratings and links (opened in your browser)
https://letterboxd.com/

**TheIntroDB** — intro and credits times (optional "Online skip times")
Keyless reads from https://api.theintrodb.org/v4/. Data © TheIntroDB contributors.
https://theintrodb.org/ — its terms of use must be confirmed before public release.

**SkipDB** — intro and credits times (fallback, optional "Online skip times")
Keyless reads from https://api.skipdb.tv/. SkipDB data is made available under the
Open Database License (ODbL) 1.0 with a Service Provider Reciprocity obligation.
https://skipdb.tv/data — https://opendatacommons.org/licenses/odbl/1-0/
LionLibrary only displays segment times in memory during playback; it does not store,
redistribute or publish a derived database.

## Media Playback

**Media3 / ExoPlayer** — Apache License 2.0
Copyright Google LLC.
https://github.com/androidx/media

**FFmpeg audio for Media3** uses FFmpeg under LGPL 2.1 or later and the AndroidX
wrapper under Apache 2.0. The [decoder source and build details](app/libs/README.md)
identify the exact binary and explain how to rebuild or replace the shared library.

**libVLC (VideoLAN)** — GNU Lesser General Public License v2.1 (LGPLv2.1)
Copyright VideoLAN and VLC authors.
https://code.videolan.org/videolan/vlc-android
libVLC is used as a compiled library dependency without modification to its
source. Per LGPLv2.1, this permits use in a non-GPL application provided the
library remains dynamically linked (standard for Android AAR dependencies)
and any modifications to libVLC itself are shared under the same license.
This application does not modify libVLC's source.
Note: "VLC" and the VLC logo are trademarks of VideoLAN. LionLibrary is an
independent application and is not affiliated with or endorsed by VideoLAN.

## Fonts

**Inter** — SIL Open Font License 1.1, Copyright 2016 The Inter Project Authors
https://github.com/rsms/inter

**Arimo** — SIL Open Font License 1.1, Copyright 2026 The Arimo Project Authors
https://github.com/googlefonts/arimo

**Roboto** — SIL Open Font License 1.1, Copyright 2011 The Roboto Project Authors
https://github.com/googlefonts/roboto-classic

## Core Framework & Architecture

**Kotlin** — Apache License 2.0, JetBrains
**Jetpack Compose / AndroidX / Material 3 / Navigation** — Apache License 2.0, Google LLC
**Koin** (dependency injection) — Apache License 2.0
**Room** (database) — Apache License 2.0, Google LLC
**DataStore** (preferences) — Apache License 2.0, Google LLC
**ProfileInstaller** (baseline profile installation) — Apache License 2.0, Google LLC

## Networking & Data

**Retrofit** — Apache License 2.0, Square, Inc.
**OkHttp** — Apache License 2.0, Square, Inc.
**Kotlinx Serialization / Coroutines** — Apache License 2.0, JetBrains

## Images

**Coil** (image loading) — Apache License 2.0

## Adapted sample code

**Jetsnack** (android/compose-samples) — Apache License 2.0, Copyright 2020 The Android Open Source Project. The poster-to-Details shared transition is adapted from it.

---

Full license texts ship inside the app (Settings > About) and are also available at:
- Apache 2.0: https://www.apache.org/licenses/LICENSE-2.0
- LGPLv2.1: https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html
- SIL OFL 1.1: https://openfontlicense.org/
