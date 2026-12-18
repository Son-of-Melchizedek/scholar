# Scholar — desktop + mobile

An AI study companion: a native Android app (Jetpack Compose) and a self-contained web app that runs on desktop and phone browsers.

**Open the web app:** https://son-of-melchizedek.github.io/scholar/

## Structure

| Path | What it is |
|---|---|
| `android/` | Jetpack Compose app — package `com.scholar.learning`. |
| `android/app/src/main/java/com/scholar/learning/data/` | Repository, Room database, LLM client, provider models, prefs. |
| `android/app/src/main/java/com/scholar/learning/ui/` | Screens and the glass component set (nav, surfaces). |
| `web/scholar.html` | Web app (desktop + mobile) — one self-contained file, no build step. |
| `.github/workflows/pages.yml` | Publishes `web/scholar.html` to GitHub Pages as `index.html`. |
| `tests/` | Test suite, including LLM error-leak audits. |
| `dist/` | Build output. |

## Web app (v4)

- **Socratic Tutor** — a MODE toggle in Ask Scholar that runs the Jane Street `socratic-tutor` protocol: the model asks one question at a time, starts with a short diagnostic, earns levels 0–5 per subskill, never flatters, runs spaced review, and answers the commands `show progress`, `harder`, `easier`, `just tell me`. The model ends every reply with a fenced `socratic` JSON state block; the app strips it from the bubble, stores it in `localStorage['scholar.socratic']`, and renders the live skill map.
- **Next 5 minutes** — one card on Home that picks the single best next action from the learner's own data: due reviews first, then the next uncleared stage, then the weakest Socratic subskill to re-test.
- **Draft recovery** — the chat draft is saved per thread and restored after a reload.
- Everything else from v3 stays: courses, streaming lessons, review queue with spaced repetition, export/import, themes, light/dark.

## Branches

- **`compose-redesign`** (default) — current line of work: Compose rewrite, warm-academic theme
  (brass/parchment, Fraunces), glass components, 5-tab nav shell, quest engine v2.1.
- **`main`** — the earlier stable state, kept as-is (a deliberate revert to the Scholar 3.0.0
  release asset).

`compose-redesign` is ahead of `main` by 19 commits. Both are preserved; nothing was collapsed.

## Design

Warm-academic: brass and parchment on ink, Fraunces for display, pill controls. The look is
enforced through theme tokens in the Compose theme layer and mirrored in the web build's CSS
custom properties.

## Building

Android build requires a JDK and the Android SDK (`android/local.properties` pointing at the SDK —
`local.properties` is deliberately untracked). Open `web/scholar.html` directly for the web build.

## AI provider keys

No keys are committed, and none remain in this repository's history — a key that was previously
hardcoded in `web/scholar.html` was removed and the history was rewritten to purge it. The provider
key is supplied at runtime and stored in app preferences.

If the app starts without a key configured, open Settings and paste one in. Keys belong in the
settings UI or a local untracked file — never in a committed file, since the web build ships as a
release asset.
