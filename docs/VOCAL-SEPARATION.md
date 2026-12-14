# Vocal separation and karaoke: how it works here, and what else exists

Dizzer's "Remove vocals" is **not** AI stem separation and not a downloaded
backing track. It computes what's left of the voice from the finished stereo
mix the listener is already playing. This page explains the method, why the
obvious alternatives (cloud APIs, on-device neural networks) are not the
default, and what would have to change to use them.

## The method in the app today: DUET centre masking

[`CentreExtractor`](../src/app/src/main/java/dev/shark/dizzer/playback/CentreExtractor.kt)
cuts the stereo signal into overlapping frames (2048 samples, 512 hop, Hann),
takes an FFT of each channel, and looks at every frequency bin of every frame
separately — the DUET idea (Rickard 2007): in a two-channel mix, each source
occupies a place on the stage described by how much louder it is on one side
(level difference) and how much later it arrives there (phase difference).
A lead voice is mixed dead centre — equal level, no delay — so per bin:

- `centreWeight` is a soft Gaussian over the level-difference and phase
  measurements. Perfectly centred cells score ≈ 1; hard-panned or
  anti-phase cells score ≈ 0.
- The common part `C = (L + R) / 2` is subtracted from both channels,
  scaled by `amount × centreWeight × bandWeight × transientScale`.
  Subtracting only the common part leaves the side signal `S = (L − R) / 2`
  untouched, so panned instruments don't duck with the voice.

Three musical priors keep it from sounding like a hole punched in the mix:

1. **Voice-band shaping** — full strength roughly 250 Hz–4 kHz, tapering
   below 250 Hz (bass/kick fundamentals) and above 4 kHz (sibilance/air).
2. **Transient protection** — spectral flux against the previous frame
   detects attacks (kick/snare hits are centred too) and gives most of the
   removal back on those frames; sustained tones, i.e. held vocals, are
   removed in full.
3. **Wide centre tolerance** — real vocals carry stereo reverb, so they are
   never mathematically centred; the level/phase widths are tuned to catch
   the voice as mixed, not as drawn on a diagram.

The same extractor runs on every playback path, before time-stretching
(a resynthesised pair no longer shares the same centre):

| Path | Where |
| --- | --- |
| Spotify engine / Soloist | `AudioOutput` (16-bit and float→16-bit) |
| YouTube Music | `VocalAudioProcessor` in `BungeeProcessorChain`, before the mixer resampler |
| Local files | `VocalAudioProcessor` in `BungeeProcessorChain` |

The one path it cannot reach is the official Spotify Web Player SDK: that
audio never passes through Dizzer. The player hides the control there.

Known limits, honestly: centred instruments (kick, snare body, centred
piano/guitar, backing-vocal stacks) are removed with the voice; in mono
downmix the remaining side signal largely cancels, so karaoke on a single
phone speaker sounds quieter and thinner than on stereo headphones. No
method that starts from a finished stereo mix can do better than
approximately this — a real instrumental is a separate recording.

## Why not a cloud separation API?

Researched 2026-12. Free tiers exist, and none fits a streaming player:

| Service | Free tier | Why not here |
| --- | --- | --- |
| Audo.ai | First 45 s of a file, 3 uses/day, no key | 45 s of a 3-minute song; a few uses a day |
| Disband | ~5 songs/day of free credits | API key must stay server-side (their docs say so explicitly); per-song job queue |
| StemSplit | 5 free minutes for new users | Upload + job polling; credits after |
| StemConsole | Vocal remover + basic split, 5 songs/month free | Monthly quota; MP3 stems on free plan |

Structural problems beyond quotas:

- **Latency.** Separation is a queued job (tens of seconds to minutes).
  A playback effect needs the next frame in ~10 ms. Karaoke would mean
  "wait, then play a different file", i.e. a download-and-replace feature,
  not an effect — and the queue position changes every play.
- **Keys in the APK never stay secret.** Any API key shipped in the app is
  extractable from the APK within hours and billed to the maintainer.
  These services expect a server holding the key and issuing upload URLs.
- **Uploading the music.** The app would have to record/decode the whole
  track and upload a copyrighted recording to a third party, per play.
  YouTube Music streams are signed, expiring URLs; there is no file to
  send without first capturing the decoded audio.
- **Stems expire** (Disband deletes them within the hour), so nothing can
  be cached across plays.

A cloud option could exist as an explicit, opt-in "download an instrumental
of this song" action with the listener's own API key — a deliberate feature
with terms and costs attached, not a silent default.

## The real upgrade path: on-device neural separation

Models that run on a phone today, from the same research:

- **MDX-Net via LiteRT** (~28 MB fp16 `.tflite`, e.g. UVR-MDXNET-9482;
  ~64 MB for the Voc FT vocal fine-tune). Host computes STFT → model →
  iSTFT in ~5.9-second segments at 44.1 kHz. Measured on a mid-range
  Snapdragon (Redmi Note 10 Pro / SD732G class): XNNPACK-fp16 at roughly real-time
  (RTF ≈ 1.0), GPU delegate faster. Quality is a different league from
  centre masking — it removes the voice *and keeps the centred drums*.
- **HT-Demucs** (ONNX 304 MB / LiteRT 245 MB): much better stems, but
  ~2 GB peak RAM and flagship-class speed (RTF ≈ 0.35 on a Galaxy S23
  Ultra). Not shippable as a default in this APK.

What adopting MDX-Net actually takes — none of it is a drop-in:

1. A ~28 MB model, downloaded on first use (not bundled), with its license
   verified and attributed; model weights are not all equally licensed.
2. A LiteRT dependency and a backend ladder (GPU → XNNPACK → CPU) with a
   warm-up inference, falling back safely when a rung fails.
3. **Chunked streaming inference with lookahead**: the model consumes
   ~5.9 s segments, so karaoke would trail the picture by seconds and
   would need a pre-roll buffer fed from the player's decoder — an audio
   sink redesign, not an `AudioProcessor` swap. Seeks and track changes
   have to flush and re-prime it.
4. A settings story for devices where RTF > 1 (older phones would fall
   behind realtime and underrun).

Until that work is done and measured on real devices, centre masking
remains the shipped method: instant, free, offline, identical on every
path, and honest about its limits in the UI copy.
