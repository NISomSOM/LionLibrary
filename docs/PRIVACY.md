# Privacy and storage

LionLibrary has no account, analytics SDK, cloud library sync or app telemetry.
Videos and subtitles stay in the folders you select through Android's folder picker.
Scanning and automatic recognition retries send search titles and IDs directly to TMDB. Requests use
your saved custom API key if you supplied one, or the built-in key when available. Saving a custom
key sends it to TMDB for verification. Artwork is downloaded from TMDB's image service into private
app storage.
A small private list of artwork file sizes/modification times (`artwork_signatures.tsv`) lets
refreshes skip re-checking unchanged images; it contains only local file paths, stays on the device
and is not backed up.
While LionLibrary is open, it may send identified titles' TMDB IDs to fetch cast and
director or creator credits from TMDB and ratings for movies from Letterboxd. The app
prioritizes titles featured on Home and titles you open. Credits and ratings are stored
in its local database for offline viewing. External playback grants temporary read access
to the selected player.
Tapping a director, creator or cast credit opens a Letterboxd Cast, Crew or Studios
search for that person's name.
Tapping a rating opens the corresponding title on IMDb or Letterboxd. An IMDb tap may
look up the title's IMDb ID using its TMDB ID. If a direct link is unavailable, the app
opens a search for the title and year.

Opening or returning to Settings checks for new creator pictures on GitHub
(`avatars.githubusercontent.com`) when the saved pictures are at least five minutes old
or missing. Requests contain the creators' public GitHub IDs and the requested image size.
The last successfully downloaded pictures stay in private storage for offline use and
are excluded from backups.

Library searches stay on the device unless you tap **Search in LionDownloader** after
a search finds no matches. LionLibrary then sends the search text and media category
to LionDownloader, which searches its configured providers. You choose whether to
download a result.

Recap, intro and credits skips come first from named chapters inside the file, which
needs no network. With **Online skip times** on (Settings > Playback, on by default),
the player also asks two keyless services while a file plays, once its length is known:

- **TheIntroDB** (`api.theintrodb.org`) receives the movie's or show's TMDB ID, the season
  and episode numbers for episodes, and the file's duration in milliseconds.
- **SkipDB** (`api.skipdb.tv`) is asked when a segment has no usable duration-matched result from TheIntroDB. It
  receives the IMDb ID of the movie or show, the season and episode numbers and the
  duration in whole seconds. LionLibrary gets that IMDb ID from TMDB's external IDs
  endpoint using the same key as scanning. SkipDB requires an available TMDB key.

Both see your IP address and a `LionLibrary/<version> Android` User-Agent, like any
web request. No file names, paths, titles, account or device identifiers are sent.
Online playback answers, misses and IMDb IDs are kept in memory for the current player
session. After a library scan, the app can compare opening audio across local TV and
anime episode files. It stores the opening samples, file fingerprints and verified
timestamps in private app storage excluded from backups. Audio and fingerprints stay
on the device. With Online skip times enabled, background analysis can ask TheIntroDB
for a starting hint using the episode ID fields and duration described above.

Unidentified and combined-episode files use chapters only. Turning online skip times
off removes online-sourced buttons. Chapter and verified local intro buttons continue
to work offline.

**Online and saved subtitles** in the player searches SubDL when you tap Search.
SubDL receives your SubDL API key, the selected language, the movie or show title or TMDB
ID, and any applicable release year, season and episode numbers. It receives the selected
release ID and your API key when you download a subtitle. Downloads send the key
in a request header and do not follow redirects. You can
save or remove the key in Settings under **Online subtitles**. The player uses the same
key, which is stored privately on this device and excluded from backups. On the first
download to a read-only library folder, Android asks you to grant write access to that
same folder. Downloads are saved beside the video.
You can switch to these files offline.

Per-title track choices and per-show subtitle, timing and frame settings stay on this device.
They are excluded from Android backup and device transfer.

Room stores titles, local URIs, metadata, watchlist and progress on this device.
Android backup includes that database and portable playback preferences. It excludes
custom TMDB credentials, folder preferences/grants and downloaded artwork. After restore,
reconnect your Movies and Shows folders and run Scan Library to recover missing artwork.
Restore your custom key if you want to use it or your build requires it. Auto-scan also attempts
recovery when connected.
The database contains file URIs as library identities; they are not access grants.
Files are never deleted by scanning, repair or an availability check.
Rescanning removes library entries and associated progress for files proven missing
from a successfully read selected folder. Unavailable or partially read folders retain
their entries. Unrelated files and library records stay untouched.

Delete from device is a separate, explicitly confirmed action. If the selected library
folder has read access only, LionLibrary asks you to select that same folder in Android's
picker and remembers write access for it. Granting access does not delete anything.
You can cancel before confirming the displayed file or folder. The long-press preview on
Home and Library posters and the Jump Back In options offer deletion of a movie's
dedicated folder or a safely identified show's folder. Deleting a folder removes all
its contents. Movies in a library root or shared folder can be deleted as individual
video files when the file is safe to delete. Episode menus in Details also delete
individual video files. File deletion leaves neighboring files and sidecar subtitles
in place. The confirmation shows the exact path and warns that deletion is permanent.
Shared, ambiguous, changed or protected targets are refused. Deleting a file that
contains several episodes removes the whole episode range.
Clear watch history removes progress only; uninstalling removes private app data.
Android/your backup provider controls retention of system backups.

Debug builds redact API keys in HTTP logs. Release builds disable HTTP logging.
This privacy statement must be shipped with and reviewed against the final APK.
