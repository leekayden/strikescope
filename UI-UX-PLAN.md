# StrikeScope UI/UX plan — reaching developer-grade quality

Goal: make StrikeScope look, feel and read like the best developer-made Java
Swing apps — IntelliJ, Burp Suite, Sweet Home 3D — not like AI-vibe-coded
software. Three fronts: **visual system**, **interaction**, and **wording**.

Status: **implemented and verified** (see §7 for what shipped, §8 for open
items). Research verified 29 Nov 2026 against primary sources; anything not
verified is marked.

---

## 1. Where the app stood

**Already good — kept untouched:**

- FlatLaf dark theme; hand-painted charts; theme-aware muted colours
  (`Charts.UIManager2.sub()`).
- The `DataGate` "NO DATA" display-flag empty state — genuinely distinctive,
  aviation-native.
- HTML tooltips on every chart and map dot; the About dialog's honest voice
  ("It answers *when*, not *whether*").
- `SwingWorker` discipline, status-bar progress, headless self-test.

**Two audits ran. The first (from offscreen captures) misreported three
"collisions"; the second (on-screen, via `tools/HtmlProbe.java` + Robot)
corrected it:**

- The bold-run overlaps — "Years pooled**20**", the clipped map caption, the
  collided Validation notes — were **artifacts of offscreen BufferedImage
  painting** at this machine's display scaling. The on-screen app renders the
  same markup cleanly. No rendering bug existed; the harness now captures
  on-screen (§7, Phase 0) and the phantom "collisions" were struck from this
  plan.
- What *was* real: the map caption built one paragraph of up to eight
  sentences that showed every caveat on every visit; the heatmap row labels
  clipped ("вс 29 но"); the session locale leaked Russian day abbreviations
  and "0,51"/"15 508" formatting into an English UI; the year spinner showed
  "2,018"; the table silently hid 351k of 359k rows; dialogs were untitled;
  errors began "Could not / failed"; no keyboard shortcuts existed anywhere.

**The systematic gaps, and where each now stands:**

| Gap | Status |
|---|---|
| No keyboard shortcuts at all | fixed — Ctrl+1…8 switches screens; nav tooltips advertise them |
| Nine ad-hoc font sizes | fixed — five tokens in `Ui.java` (CAPTION 11 / MINOR 12 / BODY 13 / TITLE 14 / DISPLAY 30) |
| Hardcoded greys outside `Charts` | fixed — `Ui.muted()` blends foreground/background; palette colours stay put deliberately |
| Windows-only font | fixed — `Ui.uiFontName()` pins Segoe UI on Windows, keeps the LaF default elsewhere |
| Window state not remembered | fixed — bounds + maximised flag + last airport persist via `java.util.prefs` |
| Table silently capped at 8,000 rows | fixed — footer line when the cap bites |
| Untitled dialogs, "Could not/failed" wording | fixed — `Ui.error/info` with titles and Close buttons; "Couldn't …" pattern |
| Explanatory prose on every screen | fixed — status line + exceptions on demand; standing caveats moved to tooltips/About |
| Fixed pixel sizes at DPI | partially — harness verifies at 100 %; the 150 % Robot pass needs a desktop-free screen (§8) |
| No icons | deliberately deferred — the text-only sidebar reads clean; icons listed as polish (§8) |

---

## 2. What the best Swing apps actually do

*[PENDING RESEARCH SLOT — exemplar-apps agent (IntelliJ/JetBrains, Burp Suite,
Sweet Home 3D, yEd, BiglyBT, Moneydance, IGV, NetBeans…) still running at
implementation time. To be filled with verified techniques + URLs; the
implementation already followed the plan's own verified rules in §4.]*

## 3. The modern Swing polish stack (what to adopt)

*[PENDING RESEARCH SLOT — FlatLaf/MigLayout/HiDPI/icons agent still running.
Implemented from FlatLaf knowledge already in the codebase (defaultFont,
TitlePane.unifiedBackground) plus this plan's own rules; the agent's verified
property names/APIs land here when the research completes.]*

## 4. The text ruleset (verified)

Thirty-one rules, each verified on the cited page on 29 Nov 2026, distilled
for StrikeScope. Two provenance notes from the cross-check: JetBrains'
UI-guidelines text rules live under
`plugins.jetbrains.com/docs/intellij/…` (`jetbrains.github.io/ui` returned
404 during research), and search snippets claiming JetBrains uses sentence
case for buttons were wrong — the page says **title case** for buttons, menus
and tooltips.

### The rules StrikeScope adopts

**Voice and brevity**

1. Lead with the point; prune every excess word. "Get to the point fast."
   [MS brand voice](https://learn.microsoft.com/en-us/style-guide/brand-voice-above-all-simple-human)
2. One idea per sentence. No passive voice. Present tense.
   [JetBrains writing-short](https://plugins.jetbrains.com/docs/intellij/writing-short.html)
3. No jargon, no inner-logic narration.
   [JetBrains](https://plugins.jetbrains.com/docs/intellij/writing-short.html) ·
   [Apple](https://developer.apple.com/design/human-interface-guidelines/writing)
4. No padding pronouns: "Favorites", not "Your Favorites"; "Unable to load
   content", not "We're having trouble loading this content".
   [Apple](https://developer.apple.com/design/human-interface-guidelines/writing)
5. No exclamation points. JetBrains: they read as aggressive.
   [JetBrains punctuation](https://plugins.jetbrains.com/docs/intellij/punctuation.html)
6. "Please" only when the user is inconvenienced or the app is at fault.
   [MS word list](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/p/please)
7. No blame: "Incorrect password", never "You entered an incorrect password".
   [Win32 UX guide](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error)
8. Banned words: "error/failure" (→ problem), "failed to" (→ couldn't),
   "invalid" (→ incorrect), "abort/kill" (→ stop).
   [Win32 UX guide, verbatim list](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error)
9. Word swaps: use (not utilize), to (not in order to), remove (not eliminate).
   [MS simple words](https://learn.microsoft.com/en-us/style-guide/word-choice/use-simple-words-concise-sentences)
10. Interaction verbs: **select** (buttons, checkboxes), **choose** (options),
    **open**, **enter**, **clear**. Never "click"/"press".
    [MS interactions](https://learn.microsoft.com/en-us/style-guide/procedures-instructions/describing-interactions-with-ui)

**Capitalization and punctuation**

11. JetBrains mapping (fits FlatLaf): **title case** for button/menu action
    labels and dialog/table headers; **sentence case** for field labels,
    checkbox text, tooltip bodies, status/error body text.
    [JetBrains capitalization](https://plugins.jetbrains.com/docs/intellij/capitalization.html)
12. No trailing period on a single sentence of UI text; periods only in
    multi-sentence body copy.
    [JetBrains punctuation](https://plugins.jetbrains.com/docs/intellij/punctuation.html)
13. Ellipsis (single character …) on an action that needs more input:
    "Import FAA data…". Never three dots.
    [JetBrains punctuation](https://plugins.jetbrains.com/docs/intellij/punctuation.html)
14. No ALL-CAPS for emphasis in normal copy. (Exceptions below are deliberate.)

**Buttons and errors**

15. Buttons are specific verbs, one word when possible: "Import", not
    "Submit". Apple: "just saying 'Send' often works better than 'Let's do it!'".
    [Apple writing](https://developer.apple.com/design/human-interface-guidelines/writing) ·
    [Windows Admin Center](https://learn.microsoft.com/en-us/windows-server/manage/windows-admin-center/extend/guides/ui-text-style-guide)
16. Error dialogs close with "Close", never "OK" ("OK implies problems are OK").
    [Win32 UX guide](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error)
17. Error anatomy: what happened, why, how to fix. One message per cause.
    [Win32 UX guide](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error)
18. Never a bare "Error" title; never paste a raw exception as the body.
    Technical detail goes in a details line.
    [Apple alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) ·
    [Win32 UX guide](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error)

**Tooltips, status, empty states**

19. Tooltips are sparse, brief, and never paraphrase the visible label.
    [MS tooltip](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/t/tooltip) ·
    [GNOME](https://developer.gnome.org/hig/patterns/feedback/tooltips.html)
20. Status lines: in-progress = verb + …, success = what happened (object
    included), failure starts "Couldn't".
    [Windows Admin Center](https://learn.microsoft.com/en-us/windows-server/manage/windows-admin-center/extend/guides/ui-text-style-guide)
21. Empty state = status + cue + pathway (a button that fixes the emptiness).
    [NN/g empty states](https://www.nngroup.com/articles/empty-state-interface-design/)

**Numbers**

22. Numerals from 10 up; percentages always numerals; thousands grouped; years
    never grouped ("2018", never "2,018"); spell out the month in dates (the
    date spinner's `EEE dd MMM yyyy` already does).
    [MS numbers](https://learn.microsoft.com/en-us/style-guide/numbers)

### Deliberate exceptions (aviation genre, keep)

- `DataGate`'s "NO DATA" tag — an airliner display flag, styled as one.
- Briefing field labels (RISK, PEAK HRS, CAVEATS) — radio-briefing format.
- The wordmark "STRIKESCOPE".
Everything else follows rule 11. British spelling stays consistent
(colour, normalised, grey) everywhere.

---

## 5. Current-state audit

Superseded by §1 (as corrected by the on-screen probe) — the per-file line
references from the original audit guided the implementation and are recorded
in the commit history. The string-by-string inventory follows in §6.

## 6. The wording pass — string-by-string

Format: current text → shipped replacement (rule numbers from §4). All of
these are in `src/` now.

### 6.1 Map screen

**`MapPanel.refreshNote`** — was one paragraph of up to eight sentences,
always all shown. Now:
- status line: `3 of 3 airports plotted · 2 outside the drawn area (Alaska,
  Hawaii, territories, non-US)` — the fact, plus exceptions only when true;
- standing explanations (same scale, pooling, missing months) moved to a
  tooltip on the note; the reporting-bias caveat lives once, on Airport
  Profile and About (rule 1, 19).

**"Years pooled: 20 2005–2024"** — reworded to `Last 20 years (2005–2024)`
(plain text, no HTML bold), tooltip explains pooling ("one year is mostly
reporting noise"). The old self-collision was an offscreen artifact (§1) but
the reword stands on its own merits.

**"Show airports with: any (1+)"** — both panels now read `All airports`,
`10+ strikes` / `10+ records`, … one pattern per list.

### 6.2 Banners, status bar, gates

| Where | Shipped text | Rules |
|---|---|---|
| Demo banner | `Demo data — synthetic figures for KDEN, VIDP and WSSS. Import FAA data in Data & Import for real figures.` | 14, 1 |
| Dashboard no-data banner | `No dataset loaded. Import FAA data or load the demo in Data & Import.` | 1, 4 |
| Gate hints | `No dataset loaded. Import FAA data or load the demo in Data & Import.` / `No airport has 50+ reports — too few to build a risk model. Import the full export or load the demo.` | 1, 9 |
| Gate action | every gate now carries an `Import data…` button that jumps to Data & Import (rule 21) | 21 |
| Import busy | `Importing FAA data…` | 20 |
| Import success | `Imported 359,495 records · 2,806 airports · 1990–2026 · 13/13 fields matched` + tooltip with skipped rows and matched columns | 20 |
| Profile stats | `KDEN: 5,272 reported strikes, 7.4% involving damage. …` (%,d grouping fixed) | 22 |

### 6.3 Dialogs and errors

| Where | Shipped |
|---|---|
| Import, no rows | Title `Nothing to import` → `No usable rows in <file>. It doesn't look like an FAA strike export. Select FAA file format… for the expected layout.` |
| Import failed | Title `Import failed` → `Couldn't import <file>: <reason>` |
| Export failed | Title `Couldn't save briefing` → `Couldn't write <file>: <reason>` |
| Parser error | `Couldn't find AIRPORT_ID and INCIDENT_DATE columns in the header — this doesn't look like an FAA Wildlife Strike Database export.` |
| XLSX reader | `Couldn't read the Excel file: <reason>` |
| Backtest failure (inline) | `Couldn't run the backtest: <reason>` |
| All dialogs | titled; Close button (rule 16); raw exception class names out of the body |

### 6.4 On-screen prose

- Explorer note: one sentence (was four). Damage checkbox: `Weight by
  damaging strikes` + tooltip.
- Validation notes: two and three short sentences (was three and five).
- Validation empty charts: `Run a backtest to see predicted vs actual` /
  `… capture curve` (was "no test-period data to compare" — a non-answer).
- Data & Import help: three sentences, `Select` not `Press` (was six).
- Airports note: trimmed from six sentences to four, with the shown-count
  status appended.
- Record table cap: `Showing the first 8,000 of 359,495 records.`

### 6.5 Locale (found during visual QA, not in the original plan)

The session locale leaked into an English app: Russian day abbreviations in
the heatmap ("вс 29 но"), "0,51"/"15 508"/"2,018" number formatting. Fixed by
`Ui.pinSessionLocale()` — every entry point (app, harness, probe) pins
English; the briefing and table now read `0.51`, `15,508`; the year spinner
formats `2018`.

---

## 7. Implementation record (what shipped)

All of the below compiles, passes `StrikeScopeApp --selftest`, and is
verified on rendered output via `tools/Shot.java`.

**Phase 0 — harness.** `tools/Shot.java` captures all 8 screens × (no-data /
data) + 3 map month positions. Two capture modes: on-screen `Robot` (the
truth users see) and `--offscreen` for locked desktops/headless — with the
documented caveat that offscreen paint mis-measures HTML runs.
`tools/HtmlProbe.java` proved the offscreen artifact (Robot capture clean,
offscreen overlapped) and killed the phantom "collisions".

**Phase 1 — text.** Every string in §6 shipped; dialogs standardised through
`Ui.error/info`.

**Phase 2 — visual.** `Ui.java` tokens (type scale, muted colour, amber,
per-OS fonts, dialogs); Charts fonts moved to tokens; playhead triangle
enlarged (was nearly invisible); heatmap label column auto-fits
(`fitLabelColumn`) and preferred width tuned so the 7-day outlook no longer
opens with a horizontal scrollbar; donut lost its duplicate inner title and
gains grouped counts.

**Phase 3 — interaction.** Ctrl+1…8 screen shortcuts (+ nav tooltips);
double-click a table row → Airport Profile; Copy button on the briefing
(flashes "Copied"); window bounds + maximised state + last airport persist;
DataGate pathway button; Explorer's bar-chart strips rescued (they were
invisible since the first commit — `PAGE_END` overwrote `SOUTH` in the same
BorderLayout region).

**Phase 4 — QA.** Self-test green (`SELFTEST OK`, "13.7%" English). String
lint clean: no "Could not/failed to/invalid/please/click/…" in UI strings.
Offscreen shots re-taken at 100 %; on-screen verified via probe. The 150 %
Robot pass remains open (§8).

## 8. Open items

1. **150 % DPI on-screen pass** — desktop was locked during verification;
   run when free:
   `java -Dsun.java2d.uiScale=1.5 -cp "out;lib\flatlaf.jar" Shot .zwork\shots150`
2. **Icons** — sidebar/action icons via `FlatSVGIcon` (FlatLaf extras) are
   the natural next polish; deferred to keep the text-only look consistent.
3. **FlatLaf native window decorations** — awaiting verified property names
   from the stack research (§3) before touching the title bar.
4. **Research slots §2/§3/§8-sources** — fill from the two research agents
   when they complete.

## 9. Sources (text rules)

[MS Capitalization](https://learn.microsoft.com/en-us/style-guide/capitalization) ·
[MS Brand voice](https://learn.microsoft.com/en-us/style-guide/brand-voice-above-all-simple-human) ·
[MS Top 10 tips](https://learn.microsoft.com/en-us/style-guide/top-10-tips-style-voice) ·
[MS please](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/p/please) ·
[MS Exclamation points](https://learn.microsoft.com/en-us/style-guide/punctuation/exclamation-points) ·
[MS tooltip](https://learn.microsoft.com/en-us/style-guide/a-z-word-list-term-collections/t/tooltip) ·
[MS Numbers](https://learn.microsoft.com/en-us/style-guide/numbers) ·
[MS Describing interactions with the UI](https://learn.microsoft.com/en-us/style-guide/procedures-instructions/describing-interactions-with-ui) ·
[MS Contractions](https://learn.microsoft.com/en-us/style-guide/word-choice/use-contractions) ·
[MS Simple words](https://learn.microsoft.com/en-us/style-guide/word-choice/use-simple-words-concise-sentences) ·
[Win32 UX Guide: Error Messages](https://learn.microsoft.com/en-us/windows/win32/uxguide/mess-error) ·
[Windows Admin Center UI text style guide](https://learn.microsoft.com/en-us/windows-server/manage/windows-admin-center/extend/guides/ui-text-style-guide) ·
[Apple HIG Writing](https://developer.apple.com/design/human-interface-guidelines/writing) ·
[Apple HIG Alerts](https://developer.apple.com/design/human-interface-guidelines/alerts) ·
[Apple HIG Buttons](https://developer.apple.com/design/human-interface-guidelines/buttons) ·
[GNOME HIG Writing Style](https://developer.gnome.org/hig/guidelines/writing-style.html) ·
[GNOME HIG Tooltips](https://developer.gnome.org/hig/patterns/feedback/tooltips.html) ·
[JetBrains Capitalization](https://plugins.jetbrains.com/docs/intellij/capitalization.html) ·
[JetBrains Punctuation](https://plugins.jetbrains.com/docs/intellij/punctuation.html) ·
[JetBrains Writing Short and Clear](https://plugins.jetbrains.com/docs/intellij/writing-short.html) ·
[NN/g Error-Message Guidelines](https://www.nngroup.com/articles/error-message-guidelines/) ·
[NN/g Empty States](https://www.nngroup.com/articles/empty-state-interface-design/) ·
[NN/g Microcopy](https://www.nngroup.com/articles/3-is-of-microcopy/)
