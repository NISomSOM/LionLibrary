# FFmpeg audio decoder

LionLibrary uses the unmodified [Matinee FFmpeg build for Media3 1.11.1](https://github.com/linusbjorklund/matinee-ffmpeg/releases/tag/v1.11.1-1).
The binary includes the AC-3, E-AC-3, DTS and MPEG audio decoders built from FFmpeg 6.0.2.
FFmpeg is LGPL 2.1 or later and the Media3 wrapper is Apache 2.0. Both license texts ship in the APK.

- AAR SHA-256 is `d6800a8dd34748284090cf896152ebea936abc4bafc272fcc17e43eb0fd5f72f`.
- [Build record](media3-ffmpeg-1.11.1-1-BUILD_INFO.txt) lists the exact source revisions, toolchain and decoder flags.
- [Tagged build scripts and library replacement instructions](https://github.com/linusbjorklund/matinee-ffmpeg/tree/v1.11.1-1) explain how to rebuild the AAR and replace `libffmpegJNI.so` in an APK. To build LionLibrary against a replacement AAR, place it at the configured path in this directory, then rebuild and sign the APK with your own key.

[Media3 1.11.2](https://github.com/androidx/media/compare/1.11.1...1.11.2) uses the same [decoder_ffmpeg source tree](https://github.com/androidx/media/tree/1.11.2/libraries/decoder_ffmpeg) as 1.11.1 (Git tree b864d6fcac0e6074c57d9bbb577dd56a0ed8c759). The app uses Media3 1.11.2 with the original 1.11.1-1 decoder AAR.

Check the decoder sources and rebuild or replace this AAR before further Media3 updates. The renderer uses Media3 APIs that can change between releases.
