# Scholar

An AI study companion: a native Android app (Jetpack Compose) with a companion web build.

## Structure

| Path | What it is |
|---|---|
| `android/` | Jetpack Compose app — package `com.scholar.learning`. |
| `android/app/src/main/java/com/scholar/learning/data/` | Repository, Room database, LLM client, provider models, prefs. |
| `android/app/src/main/java/com/scholar/learning/ui/` | Screens and the glass component set (nav, surfaces). |
| `web/scholar.html` | Companion web build — one self-contained file (~132 KB). |
| `tests/` | Test suite, including LLM error-leak audits. |
| `dist/` | Build output. |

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
