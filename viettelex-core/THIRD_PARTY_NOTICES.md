# Third-Party Notices for Vietnamese Telex Support

The Vietnamese Telex integration in FrostKeys combines code and data from the following open-source projects, all used in accordance with their respective licenses. Original copyright notices are preserved verbatim.

---

## 1. `:viettelex-core` Source Code — VietTelex (MIT License)

Adapted from [ptrinh/viettelex](https://github.com/ptrinh/viettelex) (Kotlin port via [tecix/HeliBoard-Telex](https://github.com/tecix/HeliBoard-Telex)).

```text
MIT License

Copyright (c) 2026 Phil Trinh

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

---

## 2. HeliBoard Telex Integration Layer (GPL-3.0-only)

The Android/HeliBoard integration glue (`helium314.keyboard.viettelex.*` and `strings_viettelex.xml`) is adapted from [tecix/HeliBoard-Telex](https://github.com/tecix/HeliBoard-Telex) under the GNU General Public License v3.0 (see root `LICENSE`).

---

## 3. `app/src/main/assets/dicts/main_vi.dict` (CC BY 4.0)

Identical to `main_vi__experimental.dict` from [Helium314/aosp-dictionaries](https://codeberg.org/Helium314/aosp-dictionaries) (SHA-256: `410fb85388b646b6694373e83f30052040332acd2baaeb640574d3846c7c5ea4`).

- Source: [Leipzig Corpora Collection](https://wortschatz.uni-leipzig.de/en/download/) word lists compiled with `wordlist.py` and `wordlist_combined.py`.
- License: [Creative Commons Attribution 4.0 International (CC BY 4.0)](https://creativecommons.org/licenses/by/4.0/).

---

## 4. `app/src/main/assets/vnlexicon.bin` and Derived Tables in `EnglishWordLists.kt` (CC BY-SA 4.0 & Related Notices)

`vnlexicon.bin` (VNL2, 7,184 Vietnamese syllables with 1-byte frequencies) and derived tables (`CommonSyllables`, `EnglishFrequency`) originate from [ptrinh/viettelex](https://github.com/ptrinh/viettelex/blob/main/docs/DATA-SOURCES.md) and are distributed under [Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)](https://creativecommons.org/licenses/by-sa/4.0/) (see root `LICENSE-CC-BY-SA-4.0`).

Upstream statistical sources credited per VietTelex's `DATA-SOURCES.md`:
- **Vietnamese syllable list:** `hieuthi` Vietnamese syllables gist (reviewed by VietTelex maintainer as freely usable).
- **Vietnamese frequency counts:** derived from:
  - Vietnamese Wikipedia, Wikisource, Wikibooks, Wikivoyage, and Wikiquote (© Wikimedia contributors, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)).
  - Tatoeba Vietnamese sentences ([https://tatoeba.org](https://tatoeba.org), © Tatoeba contributors, [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/)).
  - OpenSubtitles Vietnamese subtitles ([http://www.opensubtitles.org/](http://www.opensubtitles.org/), via OPUS: P. Lison and J. Tiedemann, 2016, *"OpenSubtitles2016: Extracting Large Parallel Corpora from Movie and TV Subtitles"*, LREC 2016).
  - FineWeb-2 `vie_Latn` slice (© Hugging Face, [ODC-By 1.0](https://opendatacommons.org/licenses/by/1-0/); content subject to [Common Crawl Terms of Use](https://commoncrawl.org/terms-of-use)).
  - 11 entries retained from `hermitdave/FrequencyWords` (`vi_50k.txt`, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)).
  - Normalized during build using ViSoLex (MIT, © 2024 HaDung2002; dictionary not bundled).
- **English frequency tables** (in `EnglishWordLists.kt`, derived from VietTelex's `enlexicon.bin` — `enlexicon.bin` itself is not bundled):
  - Google Books Ngram Viewer data, © Google, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/) (https://books.google.com/ngrams); cleaned lists by `orgtre/google-books-ngram-frequency` ([https://github.com/orgtre/google-books-ngram-frequency](https://github.com/orgtre/google-books-ngram-frequency)), CC BY 3.0.
  - `wikipedia-word-frequency`, Copyright (c) 2015 Ilya Semenov, MIT License ([https://github.com/IlyaSemenov/wikipedia-word-frequency](https://github.com/IlyaSemenov/wikipedia-word-frequency)).

No non-sublicensable models (such as `futoswipe.bin`) are included in FrostKeys.
