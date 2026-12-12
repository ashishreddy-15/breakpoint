# Breakpoint interface design

Breakpoint is a focused workspace for practicing Java and Spring Boot. Learners should be able to resume a drill, see what is due for review, and understand the outcome of an answer at a glance.

## Visual direction

Follow Linear’s public dark theme for the neutral scale, typography, and interaction accents. Use consistent headers and view controls, a dimmer sidebar, small aligned icons, and a clear reading order. Pair the lowercase breakpoint wordmark with the 24 px monochrome “b” and detached dot. Use [one shared mark](../frontend/src/breakpoint.svg) for navigation, authentication, and the browser tab. [Linear UI refresh](https://linear.app/changelog/2026-03-12-ui-refresh) · [Linear’s design process](https://linear.app/now/how-we-redesigned-the-linear-ui)

- Serve Inter Variable locally. Use 400 for body text, 510 for medium emphasis, 590 for headings and controls, and 680 for the wordmark. Use a 15 px body, 13–14 px navigation and metadata, and a 23–32 px next-drill title. Reserve monospace for code, step numbers, and elapsed time.
- Communicate hierarchy through type, spacing, and hairline separators. Keep the main reading surface continuous. Use panels for a discrete task, a due review, an empty state, or a printable reference.
- Use one high-contrast, near-white primary button per task. Keep secondary actions neutral. Use indigo sparingly for focus, selected states, and links. Track icons are monochrome. Reserve green, amber, and red for meaningful outcomes and code syntax.

## Color and spacing

These mappings use the dark-mode CSS declarations from [linear.app](https://linear.app/) inspected on 13 December 2026. The mappings describe this app’s use of Linear’s public site palette. Keep the CSS properties in [style.css](../frontend/src/style.css) and the editor theme synchronized. Verify any palette changes against the source before updating this table.

| Role | Breakpoint token | Linear source and value |
| --- | --- | --- |
| Navigation, code, fields | `--sidebar`, `--inset` | `--color-bg-level-0` · `#08090a` |
| Reading surface | `--canvas` | `--color-bg-level-1` · `#0f1011` |
| Panel | `--panel` | `--color-bg-level-2` · `#141516` |
| Hover | `--hover` | `--color-bg-level-3` · `#191a1b` |
| Selected navigation | `--raised` | `--color-bg-tertiary` · `#232326` |
| Text and primary fill | `--text` | `--color-text-primary` · `#f7f8f8` |
| Supporting copy | `--secondary` | `--color-text-secondary` · `#d0d6e0` |
| Metadata | `--muted` | `--color-text-tertiary` · `#8a8f98` |
| Separators | `--border` | `--color-border-primary` · `#23252a` |
| Control edges | `--control-border` | `--color-border-tertiary` · `#3e3e44` |
| Focus and selected text | `--accent` | `--color-accent-hover` · `#828fff` |
| Selected fill | `--accent-soft` | `--color-accent-tint` · `#18182f` |

Use the shared 6 px control radius and 8 px panel radius. Keep 4–8 px between related elements, 10–14 px of vertical padding in rows, and 16–24 px inside panels. Let titles and descriptions wrap.

## Screen patterns

| Screen | Layout and behavior |
| --- | --- |
| Practice | Place the mode switch in the page header. Give the next drill the strongest type. Align total mastery with the tracks heading and each track’s progress with its row. Surface the next due item when one exists. Use a grouped list for tracks. |
| Track and review queue | Make each row a single link with a title, supporting detail, status where available, and a trailing navigation indicator. Provide a useful empty state. |
| Drill | Keep the step indicator above a single focused workspace. Guided mode offers the cheat card and warm-up. Interview starts at the exercise, with elapsed time visible. Review opens the appropriate retry or curveball. A successful final attempt leads to the written defense and rubric. |
| Skim sheet | Use the shared cheat card, include personal notes, and offer All Topics and Weak Spots filters. Printing uses a light page with readable code and minimal navigation chrome. |
| Authentication | Use a centered, compact form with visible labels on the canvas. Place the invite action beside the sign-in flow. Show errors next to the form. |

Desktop navigation uses a 208 px rail. At 720 px and below, the rail becomes a top header. At 520 px and below, the home overview is one column. Preserve content order across widths and keep horizontal code scrolling inside the code block or editor.

## Accessibility and implementation

- Reuse `PageTitle`, `BackLink`, `ProgressBadge`, `CheatCard`, `ErrorNotice`, and `Loading` from [shared.tsx](../frontend/src/shared.tsx). Use native links, buttons, inputs, and fieldsets for their corresponding actions.
- Preserve keyboard navigation and visible focus. Include text with status colors and keep loading and evaluation feedback announced. Target at least 4.5:1 contrast for normal text and 3:1 for essential control boundaries and focus indicators.
- Keep CodeMirror lazy-loaded from the drill page. Use the shared dark theme tokens for the editor, gutters, focus, and syntax colors. Preserve the no-autocomplete blank-slate and interview experience.
- Use local CSS and existing dependencies for basic layout and components. Keep content and review logic behind the existing API.

## Verification for UI changes

1. Run `npm --prefix frontend run build`.
2. Inspect the affected screens around 1280 px and 390 px. Check a 320 px view when changing navigation, lists, or the drill workspace. Confirm long titles wrap and code scrolls locally.
3. For shared layout changes, test authentication, practice navigation, one full drill, and the skim sheet’s print view. For state-specific changes, verify keyboard focus and the affected empty, error, disabled, and success states.
