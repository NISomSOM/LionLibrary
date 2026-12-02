# Real library folder structures

**Scope:** real Movies/Shows folder trees (names only) from the owner's phone and a friend's SD card; test input for `ScannerParityTest`. Private: never commit.
**Read this when:** you change folder traversal or filename parsing, or the parity test fails. Rules are in [modules/scanner.md](modules/scanner.md). This is a data file, so it is exempt from the 400-line limit.

Two real libraries, recorded so scanner changes can be checked against layouts people actually
have. Names only: no file contents, sizes or dates. Paths are relative to each picked folder,
one per line, in the order the device listed them. A trailing `/` marks a folder.

Use these for scanner and parser work, in particular the old-vs-new parity check in
`app/src/test/java/com/singam/lionlibrary/data/scanner/parity/ScannerParityTest.kt`, which reads
the fenced `tree` blocks below. Keep the block headers (`id`, `root`) unchanged so the test can
find them. To refresh the owner's phone layout, run from the repo root with the phone attached:

```
adb shell "cd /sdcard/Movies/Shows && find . -mindepth 1 \( -type d -printf '%P/\n' \) -o \( -type f -printf '%P\n' \)"
```

## 1. Owner's phone (internal storage, recorded 2026-10-24)

Separate Movies and Shows folders, both under `/storage/emulated/0/Movies/`.
Movies tree document id `primary:Movies/Movies`, Shows `primary:Movies/Shows`.

Notable cases: one show split across two folders, a show folder holding both `[Judas]` and
`[DKB]` releases of the same season, a season number embedded in folder names
(`Grand Blue S02`, `(Season 02)`), loose videos with no season folders, a nested `Season`
folder under a release folder, and stray non-video files (`.torrent`, `.txt`, `.jpg`, `.dat`).

```tree id=owner-movies root=primary:Movies/Movies
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Michael.2026.1080p.WEBRip.x264.AAC5.1-[YTS.BZ].mp4
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Michael.2026.1080p.WEBRip.x264.AAC5.1-[YTS.BZ].srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/YIFYStatus.com.txt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/YTS.BZ - Official site.jpg
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Slovenia.slv.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Latin American.spa.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Forced.ger.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Forced.hin.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Forced.ita.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Latin American (Forced).spa.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/SDH.eng.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Brazilian.por.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Ukraine (Forced).ukr.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/European.spa.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Ukraine.ukr.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/dut.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/fin.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/ger.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/hin.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/ita.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/nob.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/swe.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/Brazilian (Forced).por.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/dan.srt
Michael (2026) [1080p] [WEBRip] [5.1] [YTS.BZ]/European (Forced).spa.srt
Seishun.Buta.Yarou.wa.Randoseru.Girl.no.Yume.wo.Minai.1080p.BDRip.10.bits.DTS.x265-EMBER.mkv
The.Drama.2026.720p.AMZN.WEB-DL.DDP5.1.Atmos.H.264-4kHdHub.Com.mkv
```

```tree id=owner-shows root=primary:Movies/Shows
Dragon Ball Super - Beerus/
Dragon Ball Super - Beerus/[Judas] Beerus - S01E01.mkv
Dragon Ball Super - Beerus/[Judas] Beerus - S01E02.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E02.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E17.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E05.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E06.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E11.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E13.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E01.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E22.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E12.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E21.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E19.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E16.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E14.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E15.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E18.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E04.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E10.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E20.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E08.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E09.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E07.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/Young.Sheldon.S01E03.1080p.BluRay.x265-KONTRAST.mkv
Young.Sheldon.S01.1080p.BluRay.x265-KONTRAST/KONTRAST.TOP.txt
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E18.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E19.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E07.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E01.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E09.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E21.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E03.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E06.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E16.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E14.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E02.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E10.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/Extras/
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/Extras/[Judas] Ace Attorney - NCOP 02.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/Extras/[Judas] Ace Attorney - NCOP 01.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/Extras/[Judas] Ace Attorney - NCED 01.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/Extras/[Judas] Ace Attorney - NCED 02.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E12.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E08.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E04.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E20.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E22.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E17.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E24.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E13.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E15.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E05.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E11.mkv
[Judas] Ace Attorney (Season 1) [BD 1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S01E23.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E07.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E20.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E10.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E19.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E23.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E17.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E13.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E04.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E11.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E22.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E03.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E15.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E18.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E05.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E01.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E21.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E06.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E08.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E12.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E02.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E09.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E14.mkv
[Judas] Ace Attorney (Season 2) [1080p][HEVC x265 10bit][Dual-Audio][Eng-Subs]/[Judas] Ace Attorney - S02E16.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E05v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E06v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E10v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E07v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E03v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E13v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E01v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E12v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E02v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E08v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E11v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E09v2.mkv
[Judas] Seishun Buta Yarou wa Bunny Girl Senpai no Yume o Minai (Rascal Does Not Dream of Bunny Girl Senpai) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Seishun Buta - S02E04v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E03v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E01v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E02v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E06v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E09v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E05v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E08v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E04v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E10v2.mkv
[Judas] Sousou no Frieren (Frieren Beyond Journey`s End) (Season 02) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs]/[Judas] Frieren - S02E07v2.mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E06 (WEB 1080p AV1 Opus) [B1A224EA].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E07 (WEB 1080p AV1 Opus) [FE68CAA2].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E08 (WEB 1080p AV1 Opus) [D499E24C].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E11 (WEB 1080p AV1 Opus) [B9D375F0].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E03 (WEB 1080p AV1 Opus) [EF8ECF5C].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E10 (WEB 1080p AV1 Opus) [27054C6F].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E12 (WEB 1080p AV1 Opus) [6C251000].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E09 (WEB 1080p AV1 Opus) [47BBD9AD].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E02 (WEB 1080p AV1 Opus) [4B36FAE3].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E13 (WEB 1080p AV1 Opus) [EB3219BA].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E04 (WEB 1080p AV1 Opus) [AAD26E66].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E05 (WEB 1080p AV1 Opus) [9AF9302B].mkv
[Trix] Panty & Stocking with Garterbelt S02 (WEB 1080p AV1) [Dual Audio] [Multi Subs]/[Trix] Panty & Stocking with Garterbelt S02E01 (WEB 1080p AV1 Opus) [F6C19CEE].mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 03.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 26.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 38.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 08.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 20.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 19.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 05.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 07.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 29.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 15.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 25.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 30.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 24.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 17.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 33.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 35.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 12.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 22.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 16.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 14.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 06.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 28.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 32.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 11.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 18.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 36.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 09.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 23.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 02.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 04.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 34.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 01.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 37.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 13.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 10.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 27.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 31.mkv
[Anime Time] JoJo's Bizarre Adventure Part 5 - Stone Oce/[Anime Time] JoJo's Bizarre Adventure Part 6 - Stone Ocean - 21.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 02.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 12.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 07.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 10.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 06.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 05.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 01.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 09.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 08.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 03.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 04.mkv
Grand Blue S02 1080p WEBRip DD+ x265-EMBER/[EMBER] Grand Blue S2 - 11.mkv
Justice League/
Justice League/Justice League (2001) - S01E01 - Secret Origins (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E02 - Secret Origins (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E03 - Secret Origins (3) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E04 - In Blackest Night (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E05 - In Blackest Night (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E06 - The Enemy Below (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E07 - The Enemy Below (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E08 - Injustice for All (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E09 - Injustice for All (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E10 - Paradise Lost (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E11 - Paradise Lost (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E12 - War World (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E13 - War World (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E14 - The Brave and the Bold (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E15 - The Brave and the Bold (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E16 - Fury (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E17 - Fury (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E18 - Legends (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E19 - Legends (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E20 - A Knight of Shadows (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E21 - A Knight of Shadows (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E22 - Metamorphosis (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E23 - Metamorphosis (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E24 - The Savage Time (1) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E25 - The Savage Time (2) (1080p BluRay x265 YOGI).mkv
Justice League/Justice League (2001) - S01E26 - The Savage Time (3) (1080p BluRay x265 YOGI).mkv
My Adventures with Superman/
My Adventures with Superman/My Adventures with Superman S03E01 Into the New World 1080p AMZN WEB-DL DDP5 1 H 264-playWEB[EZTVx.to].mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 22.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 20.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 18.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 14.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 12.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 21.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 13.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 19.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 17.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 15.mkv
Sakamoto Days S01P02 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Sakamoto Days - 16.mkv
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/[DKB] Steel Ball Run JoJo no Kimyou na Bouken - S06E01 [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs][7F9F9E8E].mkv
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/[DKB] Steel Ball Run JoJo no Kimyou na Bouken - S06E04 [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs][6989C087].mkv
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/[DKB] Steel Ball Run JoJo no Kimyou na Bouken - S06E02 [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs][8430A4BC].mkv
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/[DKB] Steel Ball Run JoJo no Kimyou na Bouken - S06E03 [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs][17205ABC].mkv
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/[DKB] Steel Ball Run JoJo no Kimyou na Bouken - S06E05 [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs][9C6CF81C].mkv
[DKB] Steel Ball Run JoJo no Kimyou na Bouken/[DKB] Steel Ball Run JoJo no Kimyou na Bouken - S06E06 [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs][86493EC3].mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 22.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 20.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 17.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 15.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 19.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 14.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 13.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 21.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 18.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 23.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 16.mkv
Dandadan S01 1080p Dual Audio WEBRip DD+ x265-EMBER/[EMBER] Dandadan - 24.mkv
[Trix] Cyberpunk Edgerunners S02 1080p NF WEB-DL Opus5.1 AV1 HDR10+ (Dual-Audio, Multi-Sub/
[Trix] Cyberpunk Edgerunners S02 1080p NF WEB-DL Opus5.1 AV1 HDR10+ (Dual-Audio, Multi-Sub/.liondownloader/
[Trix] Cyberpunk Edgerunners S02 1080p NF WEB-DL Opus5.1 AV1 HDR10+ (Dual-Audio, Multi-Sub/.liondownloader/7a2b57c5-5f47-4c32-bfc2-d62d72a4ba04/
[Trix] Cyberpunk Edgerunners S02 1080p NF WEB-DL Opus5.1 AV1 HDR10+ (Dual-Audio, Multi-Sub/.liondownloader/7a2b57c5-5f47-4c32-bfc2-d62d72a4ba04/metadata.torrent
[Trix] Cyberpunk Edgerunners S02 1080p NF WEB-DL Opus5.1 AV1 HDR10+ (Dual-Audio, Multi-Sub/.liondownloader/7a2b57c5-5f47-4c32-bfc2-d62d72a4ba04/resume.dat
```

## 2. Friend's device (SD card, supplied 2026-10-24)

One folder, `/storage/2FFD-ACB4/Binge`, with movies at the top level and shows in `Binge/Shows`.
That makes it the case where the Shows folder sits inside the Movies folder and must be skipped
by the movie scan. Tree document id `2FFD-ACB4:Binge`, on removable storage. The app's Movies
folder is `Binge` and its Shows folder is `Binge/Shows` (confirmed by the owner).

Notable cases: loose movie files at the root next to movie folders, a collection folder
(`Ghibli Films`), empty movie folders, YTS folders padded with `.txt`/`.nfo`/`.sfv` files, a
`.sub` subtitle (not a supported sidecar), a `Subs/` subfolder, two `.srt` files in one folder,
episodes listed out of order, `Season 1` with `Trailers` and `Other` extras folders, a
`Special` (singular) folder holding only specials, a release folder wrapped inside a
same-named folder, and non-ASCII names (`8½`).

```tree id=friend-binge root=2FFD-ACB4:Binge
G.D.N. (2026) [2160p] [4K] [WEB] [5.1] [YTS.GG - YTS.BZ]/
G.D.N. (2026) [2160p] [4K] [WEB] [5.1] [YTS.GG - YTS.BZ]/G.D.N..2026.2160p.4K.WEB.x265.10bit.AAC5.1-[YTS.GG - YTS.BZ].mkv
Thalapathi_40_1991_41_Tamil_Proper_WEB_DL_1080p_UPSCALED_X265_HEVC.mkv
2046 (2004) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
2046 (2004) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/2046.2004.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
2046 (2004) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YTSYifyUP... (TOR).txt
Police Story (1985) [BluRay] [1080p] [YTS.AM]/
Police Story (1985) [BluRay] [1080p] [YTS.AM]/Police.Story.1985.1080p.BluRay.x264-[YTS.AM].mp4
Police Story (1985) [BluRay] [1080p] [YTS.AM]/Police.Story.1985.1080p.BluRay.x264-[YTS.AM].srt
Daedosiui Sarangbeob (2024) [1080p] [BluRay] [5.1] [YTS.BZ]/
Daedosiui Sarangbeob (2024) [1080p] [BluRay] [5.1] [YTS.BZ]/Daedosiui.Sarangbeob.2024.1080p.BluRay.x264.AAC5.1-[YTS.BZ].mp4
Daedosiui Sarangbeob (2024) [1080p] [BluRay] [5.1] [YTS.BZ]/YIFYStatus.com.txt
Daedosiui Sarangbeob (2024) [1080p] [BluRay] [5.1] [YTS.BZ]/Daedosiui.Sarangbeob.2024.1080p.BluRay.x264.AAC5.1-[YTS.BZ].srt
Rocky 2021 Tamil WEBDL 1080p AVC ESub (1).mkv
Kimi.wo.Aishita.Hitori.no.Boku.e.1080p.BDRip.10.bits.DD.x265-EMBER.mkv
Sing Sing (2023) [2160p] [4K] [WEB] [5.1] [YTS.MX]/
Sing Sing (2023) [2160p] [4K] [WEB] [5.1] [YTS.MX]/YIFYStatus.com.txt
Sing Sing (2023) [2160p] [4K] [WEB] [5.1] [YTS.MX]/Sing.Sing.2023.2160p.4K.WEB.x265.10bit.AAC5.1-[YTS.MX].mkv
Thevar Magan/
Thevar Magan/Thevar Magan (1992) 1080p 10Bit Tamil- HC-Esub - 1.8GB.mkv
The Station Agent (2003) [WEBRip] [1080p] [YTS.LT]/
The Station Agent (2003) [WEBRip] [1080p] [YTS.LT]/The.Station.Agent.2003.1080p.WEBRip.x264-[YTS.LT].mp4
Shows/
Shows/Samurai Champloo/
Shows/Samurai Champloo/Season 1/
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E17 - Lullabies Of The Lost (2).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E22 - Cosmic Collisions.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E24 - Evanescent Encounter (1).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E14 - Misguided Miscreants (2).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E11 - Gamblers And Gallantry.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E08 - The Art Of Altercation.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E15 - Bogus Booty.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E10 - Lethal Lunacy.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E12 - The Disorder Diaries.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E04 - Hellhounds For Hire (2).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E06 - Stranger Searching.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E26 - Evanescent Encounter (3).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E16 - Lullabies Of The Lost (1).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E25 - Evanescent Encounter (2).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E09 - Beatbox Bandits.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E18 - War Of The Words.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E20 - Elegy Of Entrapment (1).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E13 - Misguided Miscreants (1).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E05 - Artistic Anarchy.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E21 - Elegy Of Entrapment (2).mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E07 - A Risky Racket.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E19 - Unholy Union.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E02 - Redeye Reprisal.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E23 - Baseball Blues.mkv
Shows/Samurai Champloo/Season 1/Samurai Champloo - S01E03 - Hellhounds For Hire (1).mkv
Shows/Samurai Champloo/Trailers/
Shows/Samurai Champloo/Trailers/Samurai Champloo - Season 1 Trailer 1 (Dub).mkv
Shows/Samurai Champloo/Other/
Shows/Samurai Champloo/Other/Samurai Champloo - NCED -  Shiki no Uta.mkv
Shows/Samurai Champloo/Other/Samurai Champloo - NCOP - Battlecry.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E12.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E02.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E03.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E04.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E05.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E06.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E07.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E08.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E09.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E10.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com/We.Are.All.Trying.Here.S01E11.1080p.NF.WEB-DL.English.AAC2.0-Korean.AAC2.0.H.265-4kHdHub.Com.mkv
Shows/Cowboy Bebop [BD][1080p][HEVC 10bit x265][Dual Audio][Tenrai-Sensei]/
Shows/Cowboy Bebop [BD][1080p][HEVC 10bit x265][Dual Audio][Tenrai-Sensei]/Special/
Shows/Cowboy Bebop [BD][1080p][HEVC 10bit x265][Dual Audio][Tenrai-Sensei]/Special/Cowboy Bebop - S00E01 - Mish-Mash Blues.mkv
Shows/Cowboy Bebop [BD][1080p][HEVC 10bit x265][Dual Audio][Tenrai-Sensei]/Special/Cowboy Bebop - S00E03 - Knockin' On Heaven's Door.mkv
Karuppu (2026) [2160p] [4K] [WEB] [5.1] [YTS.BZ]/
3/
3/3-Moonu [2012]@Tamil Filmography.mkv
Schindlers List (1993) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
Schindlers List (1993) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YTSProxies.com.txt
Schindlers List (1993) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/Schindlers.List.1993.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
Ok Kanmani/
Ok Kanmani/@MM_Linkz OK Kanmani (2015) Tamil 1080p HDRip HEVC x264.mkv
The Revenant (2015) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
The Revenant (2015) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YTSProxies.com.txt
The Revenant (2015) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/The.Revenant.2015.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
Fantastic Mr Fox (2009) [1080p]/
Fantastic Mr Fox (2009) [1080p]/Fantastic.Mr.Fox.2009.1080p.BrRip.x264.YIFY.srt
Fantastic Mr Fox (2009) [1080p]/Fantastic.Mr.Fox.2009.1080p.BrRip.x264.YIFY.mp4
Hridayam 2022 Malayalam HQ 1080p HEVC WEB-DL DDP5.1 x265.mkv
@CC.Mundasupatti.2014.Tamil.720p.BDRip.mkv
Rocky II (1979) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
Rocky II (1979) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YIFYStatus.com.txt
Rocky II (1979) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/Rocky.II.1979.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
Amaran (2024) [1080p] [WEBRip] [x265] [10bit] [5.1] [YTS.MX]/
Amaran (2024) [1080p] [WEBRip] [x265] [10bit] [5.1] [YTS.MX]/YTSYifyUP... (TOR).txt
Amaran (2024) [1080p] [WEBRip] [x265] [10bit] [5.1] [YTS.MX]/Amaran.2024.1080p.WEBRip.x265.10bit.AAC5.1-[YTS.MX].mp4
Amaran (2024) [1080p] [WEBRip] [x265] [10bit] [5.1] [YTS.MX]/Amaran.2024.1080p.WEBRip.x265.10bit.AAC5.1-[YTS.MX].srt
The Handmaiden (2016) [2160p] [4K] [WEB] [5.1] [YTS.MX]/
The Handmaiden (2016) [2160p] [4K] [WEB] [5.1] [YTS.MX]/YIFYStatus.com.txt
The Handmaiden (2016) [2160p] [4K] [WEB] [5.1] [YTS.MX]/The.Handmaiden.2016.2160p.4K.WEB.x265.10bit.AAC5.1-[YTS.MX].mkv
Aaranya Kaandam (2010) [1080p] [WEBRip] [YTS.MX]/
Aaranya Kaandam (2010) [1080p] [WEBRip] [YTS.MX]/YTSProxies.com.txt
Aaranya Kaandam (2010) [1080p] [WEBRip] [YTS.MX]/Aaranya.Kaandam.2010.1080p.WEBRip.x264.AAC-[YTS.MX].mp4
Aaranya Kaandam (2010) [1080p] [WEBRip] [YTS.MX]/Aaranya.Kaandam.2010.1080p.WEBRip.x264.AAC-[YTS.MX].srt
Boku.ga.Aishita.Subete.no.Kimi.e.1080p.BDRip.10.bits.DD.x265-EMBER.mkv
Lucky Baskhar/
Lucky Baskhar/Lucky Baskhar (2024)[Tamil - 1080p HD AVC UNTOUCHED - x2.mkv
Almost Famous (2000) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
Almost Famous (2000) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YTSYifyUP... (TOR).txt
Almost Famous (2000) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/Almost.Famous.2000.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
Almost Famous (2000) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/Almost.Famous.2000.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].sub
Victoria (2015) [BluRay] [1080p] [YTS.AM]/
Victoria (2015) [BluRay] [1080p] [YTS.AM]/Victoria.2015.1080p.BluRay.x264-[YTS.AM].mp4
Life Is Beautiful (1997) [BluRay] [1080p] [YTS.AM]/
Life Is Beautiful (1997) [BluRay] [1080p] [YTS.AM]/Life.Is.Beautiful.1997.1080p.BluRay.x264-[YTS.AM].mp4
Die Hard (1988) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
Die Hard (1988) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/Die.Hard.1988.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
Die Hard (1988) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YTSProxies.com.txt
Ghibli Films/
Ghibli Films/Castle In The Sky (1986) [BluRay] [1080p] [YTS.AM]/
Ghibli Films/Castle In The Sky (1986) [BluRay] [1080p] [YTS.AM]/Castle.In.The.Sky.1986.1080p.BluRay.x264-[YTS.AM].mp4
Ghibli Films/Flavours Of Youth (2018) [WEBRip] [1080p] [YTS.AM]/
Ghibli Films/Flavours Of Youth (2018) [WEBRip] [1080p] [YTS.AM]/Flavours.Of.Youth.2018.1080p.WEBRip.x264-[YTS.AM].mp4
Ghibli Films/From Up On Poppy Hill (2011) [BluRay] [1080p] [YTS.AM]/
Ghibli Films/From Up On Poppy Hill (2011) [BluRay] [1080p] [YTS.AM]/From.Up.On.Poppy.Hill.2011.1080p.BluRay.x264-[YTS.AM].mp4
Ghibli Films/Nausicaa Of The Valley Of The Wind (1984) [JAPANESE] [1080p] [BluRay] [YTS.MX]/
Ghibli Films/Nausicaa Of The Valley Of The Wind (1984) [JAPANESE] [1080p] [BluRay] [YTS.MX]/YIFYStatus.com.txt
Ghibli Films/Nausicaa Of The Valley Of The Wind (1984) [JAPANESE] [1080p] [BluRay] [YTS.MX]/Nausicaa.Of.The.Valley.Of.The.Wind.1984.JAPANESE.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Ghibli Films/Nausicaa Of The Valley Of The Wind (1984) [JAPANESE] [1080p] [BluRay] [YTS.MX]/Nausicaa.Of.The.Valley.Of.The.Wind.1984.JAPANESE.1080p.BluRay.x264.AAC-[YTS.MX].srt
Ghibli Films/Only Yesterday (1991) [1080p] [DUAL-AUDIO] [x265] [HEVC] [AAC] [10bit]/
Ghibli Films/Only Yesterday (1991) [1080p] [DUAL-AUDIO] [x265] [HEVC] [AAC] [10bit]/torrent.info.nfo
Ghibli Films/Only Yesterday (1991) [1080p] [DUAL-AUDIO] [x265] [HEVC] [AAC] [10bit]/[bonkai77] Only Yesterday [1080p] [DUAL-AUDIO] [x265] [HEVC] [AAC] [10bit].sfv
Ghibli Films/Only Yesterday (1991) [1080p] [DUAL-AUDIO] [x265] [HEVC] [AAC] [10bit]/[bonkai77] Only Yesterday (1991) [1080p] [DUAL-AUDIO] [x265] [HEVC] [AAC] [10bit].mkv
Ghibli Films/The Tale Of The Princess Kaguya (2013) [1080p] [BluRay] [5.1] [YTS.MX]/
Ghibli Films/The Tale Of The Princess Kaguya (2013) [1080p] [BluRay] [5.1] [YTS.MX]/The.Tale.Of.The.Princess.Kaguya.2013.1080p.BluRay.x264.AAC5.1-[YTS.MX].mp4
Ghibli Films/The Wind Rises (2013) [1080p] [BluRay] [YTS.MX]/
Ghibli Films/The Wind Rises (2013) [1080p] [BluRay] [YTS.MX]/The.Wind.Rises.2013.1080p.BluRay.x264.AAC-[YTS.MX].srt
Ghibli Films/The Wind Rises (2013) [1080p] [BluRay] [YTS.MX]/The.Wind.Rises.2013.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Pickpocket (1959) [1080p] [BluRay] [YTS.MX]/
Ra.One (2011) [720p] [BluRay] [YTS.MX]/
Ra.One (2011) [720p] [BluRay] [YTS.MX]/Ra.One.2011.720p.BluRay.x264.AAC-[YTS.MX].srt
Ra.One (2011) [720p] [BluRay] [YTS.MX]/Subs/
Ra.One (2011) [720p] [BluRay] [YTS.MX]/Subs/rum.srt
Ra.One (2011) [720p] [BluRay] [YTS.MX]/YTSYifyUP... (TOR).txt
Ra.One (2011) [720p] [BluRay] [YTS.MX]/Ra.One.2011.720p.BluRay.x264.AAC-[YTS.MX].mp4
Tokyo Sonata (2008) [1080p] [BluRay] [YTS.MX]/
Tokyo Sonata (2008) [1080p] [BluRay] [YTS.MX]/Subs/
Tokyo Sonata (2008) [1080p] [BluRay] [YTS.MX]/Subs/English.srt
Tokyo Sonata (2008) [1080p] [BluRay] [YTS.MX]/Tokyo.Sonata.2008.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Tokyo Sonata (2008) [1080p] [BluRay] [YTS.MX]/Tokyo.Sonata.2008.1080p.BluRay.x264.AAC-[YTS.MX].srt
Anatomy Of A Murder (1959) [BluRay] [1080p] [YTS.AM]/
Anatomy Of A Murder (1959) [BluRay] [1080p] [YTS.AM]/Anatomy.Of.A.Murder.1959.1080p.BluRay.x264-[YTS.AM].mp4
Anatomy Of A Murder (1959) [BluRay] [1080p] [YTS.AM]/Anatomy.Of.A.Murder.1959.1080p.BluRay.x264-[YTS.AM].srt
Swallowtail Butterfly (1996) [1080p] [BluRay] [5.1] [YTS.MX]/
Swallowtail Butterfly (1996) [1080p] [BluRay] [5.1] [YTS.MX]/YIFYStatus.com.txt
Swallowtail Butterfly (1996) [1080p] [BluRay] [5.1] [YTS.MX]/Swallowtail.Butterfly.1996.1080p.BluRay.x264.AAC5.1-[YTS.MX].srt
Swallowtail Butterfly (1996) [1080p] [BluRay] [5.1] [YTS.MX]/Swallowtail.Butterfly.1996.1080p.BluRay.x264.AAC5.1-[YTS.MX].mp4
The Art Of Racing In The Rain (2019) [BluRay] [1080p] [YTS.LT]/
The Art Of Racing In The Rain (2019) [BluRay] [1080p] [YTS.LT]/The.Art.Of.Racing.In.The.Rain.2019.1080p.BluRay.x264-[YTS.LT].mp4
Wake Up Sid (2009) [1080p] [BluRay] [5.1] [YTS.MX]/
Inside Llewyn Davis (2013) [1080p]/
Inside Llewyn Davis (2013) [1080p]/Inside.Llewyn.Davis.2013.1080p.BluRay.x264.YIFY.mp4
Inside Llewyn Davis (2013) [1080p]/Inside.Llewyn.Davis.2013.1080p.BluRay.x264.YIFY.srt
Rockstar (2011) [1080p] [BluRay] [5.1] [YTS.MX]/
Rockstar (2011) [1080p] [BluRay] [5.1] [YTS.MX]/Rockstar.2011.1080p.BluRay.x264.AAC5.1-[YTS.MX].mp4
Rockstar (2011) [1080p] [BluRay] [5.1] [YTS.MX]/YTSProxies.com.txt
Once Upon A Time In America (1984) [BluRay] [1080p] [YTS.AM]/
Once Upon A Time In America (1984) [BluRay] [1080p] [YTS.AM]/Once.Upon.A.Time.In.America.1984.1080p.BluRay.x264-[YTS.AM].mp4
Another Round (2020) [1080p] [BluRay] [YTS.MX]/
Another Round (2020) [1080p] [BluRay] [YTS.MX]/Another.Round.2020.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Days Of Being Wild (1990) [1080p] [BluRay] [YTS.MX]/
Days Of Being Wild (1990) [1080p] [BluRay] [YTS.MX]/Days.Of.Being.Wild.1990.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Days Of Being Wild (1990) [1080p] [BluRay] [YTS.MX]/YTSYifyUP... (TOR).txt
Days Of Being Wild (1990) [1080p] [BluRay] [YTS.MX]/Days.Of.Being.Wild.1990.1080p.BluRay.x264.AAC-[YTS.MX].srt
La Haine (1995) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
La Haine (1995) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/La.Haine.1995.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
La Haine (1995) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YTSYifyUP... (TOR).txt
Kamome Shokudo (2006) [1080p] [BluRay] [YTS.MX]/
Kamome Shokudo (2006) [1080p] [BluRay] [YTS.MX]/Kamome.Shokudo.2006.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Kamome Shokudo (2006) [1080p] [BluRay] [YTS.MX]/Kamome.Shokudo.2006.1080p.BluRay.x264.AAC-[YTS.MX].srt
Kamome Shokudo (2006) [1080p] [BluRay] [YTS.MX]/YTSYifyUP... (TOR).txt
The Thing (1982) [2160p] [4K] [WEB] [5.1] [YTS.MX]/
The Thing (1982) [2160p] [4K] [WEB] [5.1] [YTS.MX]/The.Thing.1982.2160p.4K.WEB.x265.10bit.AAC5.1-[YTS.MX].mkv
The Thing (1982) [2160p] [4K] [WEB] [5.1] [YTS.MX]/YTSProxies.com.txt
Eraserhead (1977) [1080p] [BluRay] [YTS.MX]/
Eraserhead (1977) [1080p] [BluRay] [YTS.MX]/YIFYStatus.com.txt
Eraserhead (1977) [1080p] [BluRay] [YTS.MX]/Eraserhead.1977.1080p.BluRay.x264.AAC-[YTS.MX].mp4
Like Stars On Earth (2007) [BluRay] [1080p] [YTS.AM]/
Like Stars On Earth (2007) [BluRay] [1080p] [YTS.AM]/Like.Stars.On.Earth.2007.1080p.BluRay.x264-[YTS.AM].mp4
Like Stars On Earth (2007) [BluRay] [1080p] [YTS.AM]/Like.Stars.On.Earth.2007.1080p.BluRay.x264-[YTS.AM].srt
Boogie Nights (1997) [BluRay] [1080p] [YTS.AM]/
Boogie Nights (1997) [BluRay] [1080p] [YTS.AM]/Boogie.Nights.1997.1080p.BluRay.x264-[YTS.AM].mp4
Persona (1966) [BluRay] [1080p] [YTS.AM]/
Persona (1966) [BluRay] [1080p] [YTS.AM]/Persona.1966.1080p.BluRay.x264-[YTS.AM].mp4
High Noon (1952) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/
High Noon (1952) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/YIFYStatus.com.txt
High Noon (1952) [2160p] [4K] [BluRay] [5.1] [YTS.MX]/High.Noon.1952.2160p.4K.BluRay.x265.10bit.AAC5.1-[YTS.MX].mkv
8½ (1963) [1080p] [BluRay] [YTS.MX]/
8½ (1963) [1080p] [BluRay] [YTS.MX]/8½.1963.1080p.BluRay.x264.AAC-[YTS.MX].mp4
```

Last verified: 2026-11-23 (trees recorded 2026-10-24; the parity test passed on them today). UNVERIFIED: whether the phone's library has changed since.
