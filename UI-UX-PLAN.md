# StrikeScope UI/UX plan — reaching developer-grade quality

Goal: make StrikeScope look, feel and read like the best developer-made Java
Swing apps — IntelliJ, Burp Suite, Sweet Home 3D — not like AI-vibe-coded
software. Three fronts: **visual system**, **interaction**, and **wording**.

Method: primary-source research on what the best Swing apps do (sections
2–4, every claim carries its source URL), a full audit of this codebase
(section 5), and a string-by-string rewrite of the app's text (section 6).
Research verified 29 Nov 2026. Anything not verified against a primary
source is marked.

---

## 1. Where the app stands

**Already good — keep, don't touch:**

- FlatLaf dark theme with `defaultFont` Segoe UI 13 (`StrikeScopeApp.java:37-39`).
- The `DataGate` "NO DATA" display-flag empty state (`DataGate.java`) — this
  is a genuinely distinctive, aviation-native choice. Best empty state in any
  student app; keep it.
- HTML tooltips on every hand-painted chart and on map dots — structured,
  brief, factual.
- The About dialog's honesty: "It answers *when*, not *whether*" and the
  Limitations list are exactly the right voice.
- `SwingWorker` for import and backtest; progress on the status bar; EDT
  discipline looks correct; a headless self-test exists.
- Briefing export with aviation-genre field labels (RISK, PEAK HRS, CAVEATS).

**The three visible failures (all reproduced in `.zwork/shot-allyear-v4.png`
and `shot-july-v4.png`):**

1. `MapPanel.java:234` — the "Years pooled: **20** 2005–2024" HTML label
   collides with its own bold run next to the taller slider. Reads
   "Years pooled**20**". A label overlapping itself is the single fastest way
   to look unfinished.
2. `MapPanel.java:486-521` (`refreshNote`) — the bottom caption builds one
   paragraph of up to eight sentences. It clips at the window edge and its
   bold runs overlap other text. Every caveat is always shown, so the one
   fact the user needs ("3 of 3 airports plotted") drowns.
3. Same screenshot — the legend row and the seasonal curve caption ("damaging
   strikes by month… peak in Dec") render in ~9 px text at fixed pixel sizes.

**The systematic gaps** (why it still reads "AI-made" despite the good bones):

| Gap | Evidence |
|---|---|
| No keyboard shortcuts at all | No `KeyStroke`/`InputMap`/menu bar anywhere in `src/` |
| No type scale — nine ad-hoc font sizes | 10, 11, 11.5, 12.5, 13, 13.5, 14, 16, 30 via `deriveFont` across panels |
| ~17 hardcoded colors outside `Charts` | banner `255,179,0`, sidebar `#8aa`, About `#7a8a99`, status `150,160,175` — none read from `UIManager`, so they break if a theme is added |
| Font hardcoded for Windows | `Segoe UI` exists on Windows only; macOS falls back silently |
| Window state not remembered | fixed 1240×820 every launch (`MainFrame.java:54`); last screen/airport lost |
| Table silently capped | `RecordModel` shows 8,000 of up to 359,495 rows, no note (`DataPanel.java:236`) |
| Dialogs inconsistent | several `JOptionPane.showMessageDialog` calls untitled → bare "Message" titles; errors start "Could not / failed" (banned wording, see §4) |
| Explanatory prose on every screen | Explorer note (4 sentences), Validation notes (5 sentences), map caption (8 sentences) — the app narrates itself constantly |
| Fixed pixel layout sizes | `Dimension(900,470)`, `(900,92)`, `(220,30)` — break at 125–150 % Windows DPI and with longer locale strings |
| No icons | sidebar is text-only; buttons text-only |

---

## 2. What the best Swing apps actually do

*[PENDING RESEARCH — section filled from exemplar-apps research agent; verified techniques + sources to be inserted]*

## 3. The modern Swing polish stack (what to adopt)

*[PENDING RESEARCH — section filled from FlatLaf/MigLayout/HiDPI/icons research agent; verified API + property names to be inserted]*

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
8. Banned words: "error/failure" (→ problem), "failed to" (→ unable to/couldn't),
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

22. Numerals from 10 up; percentages always numerals; spell out the month in
    dates (the date spinner's `EEE dd MMM yyyy` already does this — keep it).
    [MS numbers](https://learn.microsoft.com/en-us/style-guide/numbers)

### Deliberate exceptions (aviation genre, keep)

- `DataGate`'s "NO DATA" tag — an airliner display flag, styled as one.
- Briefing field labels (RISK, PEAK HRS, CAVEATS) — radio-briefing format.
- The wordmark "STRIKESCOPE".
Everything else in normal copy uses sentence/title case per rule 11. British
spelling is already consistent (colour, normalised) — keep it everywhere,
including "grey".

---

## 5. Current-state audit

*[Section 1 above carries the audit; the per-file line references there are the audit output. Detailed string inventory in §6.]*

## 6. The wording pass — string-by-string

Every rewrite below applies the §4 rules to strings that exist in `src/`
today. Format: current text → replacement, with rule numbers.

### 6.1 Map screen — the worst offender

**`MapPanel.refreshNote` (MapPanel.java:486-521).** Eight sentences, always
all shown, clips and overlaps. Restructure as progressive disclosure:

- Status line (one sentence, rule 20): `3 of 3 airports plotted`
- Exception cases get their own short line **only when true**:
  - `2 have no coordinates in the file`
  - `2 outside the drawn area (Alaska, Hawaii, territories not drawn)`
  - `12 hidden by the strike filter`
- Standing explanations (same scale, pooling, reporting bias) move to a
  tooltip on the legend and to About. The user should not re-read a
  methodology paragraph on every visit (rules 1, 19).

**"Years pooled: **20** 2005–2024" (MapPanel.java:234).** Fix the
collision (§1 failure 1), then reword — "pooled" is jargon-y and the two
numbers fight (rule 3): `Last 20 years (2005–2024)`; tooltip: `Pools the
most recent years into one season. One year is mostly reporting noise.`

**"Show airports with: any (1+)" (MapPanel.java:118-120).** Items mix
styles: `any (1+)`, `10+ strikes`, `50+ strikes`. One pattern: `All
airports`, `10+ strikes`, `50+ strikes`, `250+ strikes`.

**Playhead triangle** over the July bar is near-invisible — not wording,
listed here because the same screenshot shows it: enlarge, or highlight the
selected bar directly.

### 6.2 Banners, status bar, gates

| Where | Current | Replacement | Rules |
|---|---|---|---|
| Demo banner `MainFrame.java:159` | `DEMO DATA: synthetic numbers for KDEN, VIDP and WSSS. Import the FAA Excel export in Data & Import for real analysis.` | `Demo data — synthetic figures for KDEN, VIDP, WSSS. Import FAA data in Data & Import for real figures.` | 14, 1 |
| Dashboard banner `DashboardPanel.java:150` | `No dataset loaded. Open Data & Import, import the FAA Excel file or load the demo dataset, then come back.` | `No dataset loaded. Import FAA data or load the demo in Data & Import.` | 1, 4 |
| Gate hint `MainFrame.java:171` | `No dataset loaded. Import the FAA export, or load the demo dataset, in Data & Import.` | `No dataset loaded. Import FAA data or load the demo in Data & Import.` | 9 |
| Gate hint (too small) `MainFrame.java:173` | `No airport in this dataset has 50 or more reports, so no risk model can be built. Import the full FAA export, or load the demo dataset.` | `No airport has 50+ reports — too few to build a risk model. Import the full export or load the demo.` | 1 |
| Busy `DataPanel.java:103` | `Importing FAA data… (large exports take a minute or two)` | `Importing FAA data…` (duration expectation lives once in the help text) | 20 |
| Import success `DataPanel.java:137` | `Imported 359,495 records, skipped 0 rows, 2,806 airports, years 1990-2026, columns matched: AIRPORT_ID (KDEN…), … (13 of 13 fields found)` | `Imported 359,495 records · 2,806 airports · 1990–2026 · 13/13 fields matched` + `Details…` for the column list | 20 |
| Busy `AnalysisPanels.java:361` | `Running backtest for KDEN…` | keep — already rule-20 shape | — |

### 6.3 Dialogs and errors

| Where | Current | Replacement | Rules |
|---|---|---|---|
| Import error `DataPanel.java:143` | `Import failed: <raw exception>` (untitled dialog) | Title `Import failed` → text `Couldn't import <filename>. <one-line cause>. See strikescope-update.log for details.` | 8, 17, 18 |
| No-rows dialog `DataPanel.java:130` | `No usable rows found. Check that this is an FAA Wildlife Strike Database export (Excel or CSV), and see the FAA file format dialog for the expected layout.` | Title `Nothing to import` → `No usable rows in <filename>. It doesn't look like an FAA strike export. Select FAA file format… for the expected layout.` | 17, 10 |
| Export error `DashboardPanel.java:238` | `Could not write file: <msg>` | Title `Couldn't save briefing` → `Couldn't write <filename>: <reason>` | 8, 18 |
| Backtest failure `AnalysisPanels.java:391` | `Backtest failed: <msg>` | Title `Backtest failed` → `Couldn't run the backtest: <reason>` | 8 |
| Format dialog title `DataPanel.java:228` | `FAA NWSD Excel format` vs button `FAA file format…` | Title matches the button: `FAA file format` | 11 |
| All `JOptionPane` uses | bare `showMessageDialog` | every dialog gets a title + the right button verb (Close for information, specific verb for confirmation) | 16 |

### 6.4 On-screen prose

| Where | Current | Replacement | Rules |
|---|---|---|---|
| Explorer note `AnalysisPanels.java:58` | 4 sentences under the heatmap | `Dawn and dusk columns usually dominate — bird movement peaks at sunrise and sunset.` Move the damage-weighted sentence to the checkbox tooltip. | 1, 19 |
| Damage checkbox `AnalysisPanels.java:30` | `Weight by damaging-strike frequency` | `Weight by damaging strikes` + tooltip `Scales the index by how often strikes in this month caused damage.` | 11, 19 |
| Validation curve note `AnalysisPanels.java:276` | 3 sentences | `The dashed diagonal is a useless model. The solid curve bulging above it means risk concentrates where the model says.` | 1 |
| Validation compare note `AnalysisPanels.java:285` | 5 sentences | `Grey: what the model expected. Amber: what the test years recorded. Hover a month for exact numbers.` | 1, 19 |
| Profile stats `AnalysisPanels.java:240` | ends `These are REPORTED strikes, so cross-airport comparison mostly measures reporting effort.` | keep here — and delete the same caveat from the map caption (say it once per screen, rule 1) | — |
| Data help `DataPanel.java:62` | 6 sentences, starts `How to get real data:`, uses `Press` | `Download the Excel export from wildlife.faa.gov and import it here — nothing to convert. The full export is about 160 MB and streams in a minute or two. Select FAA file format… for the columns the app reads.` | 10, 1 |
| Table cap `DataPanel.java:236` | silent 8,000-row cap | footer line: `Showing the first 8,000 of 359,495 records.` | honesty, 20 |

### 6.5 Window title and identity

- `MainFrame.java:52` — title is just `StrikeScope`. Add context:
  `StrikeScope — KDEN` when data is loaded, `StrikeScope — demo data` for the
  demo set. (Airline displays always carry the source; so should the window.)
- Sidebar brand line `MainFrame.java:74` — keep the wordmark; `student
  project AY2026/27` can move to About (the sidebar is furniture, not prose).

---

## 7. Phased implementation

*[PENDING RESEARCH — final ordering calibrated against the FlatLaf/stack findings; task content below is already app-specific.]*

**Phase 0 — regression harness (half a session).**
Promote `.zwork/MapShot.java` into `tools/` as a screenshot harness: capture
Dashboard, Explorer, Airports, Risk Map (All year + July), Profile,
Validation, Data & Import, plus a no-data run, at 100 % and 150 % Windows
scaling. Every later phase gets judged on these images, not on memory.

**Phase 1 — text pass (one session, no layout risk).**
Apply §6 string-by-string; fix the two caption/label overflow bugs on the
way (§1 failures 1–2). Add the missing dialog titles. Re-run the harness.

**Phase 2 — visual system.**
Type scale (4 sizes: 12 caption, 13 body, 14 nav/title, 24 display —
replacing nine ad-hoc sizes); move hardcoded colors to `UIManager` keys so a
theme switch can't break them; spacing pass on control rows; legend/curve
label legibility; cross-platform font stack.

**Phase 3 — interaction.**
Ctrl+1…8 screen accelerators; double-click a table row → Airport Profile;
Copy button next to the briefing; window state (size/position/last screen/
last airport) persisted via `java.util.prefs`; FlatLaf window decorations;
DataGate gains a pathway button (rule 21: the empty state's hint gets a
`Import data…` action, not just a sentence).

**Phase 4 — QA definition of done.**
- Read every new string aloud once; split anything over ~15 words.
- One red thread per screen: status line short, exceptions on demand,
  methodology in About.
- Harness screenshots at 100/125/150 %: no clipped or overlapping text.
- All dialogs titled, right verb, no raw exceptions.
- Keyboard pass: every screen reachable without the mouse.
- Theme sanity: hardcoded-color count outside `Charts` = 0.

---

## 8. Sources

*[PENDING — consolidated source list assembled from the research agents]*
