# Android design system — Alumni Connect AI

This document records the visual identity **extracted from the approved design source** and how it is
implemented in native Jetpack Compose. It is a transcription and implementation document, not a
redesign: no colour, font, radius or size below was invented for the Android client.

## 1. Source of truth

| Source | Location | What it provided |
| --- | --- | --- |
| Approved UI redesign (single-page specification) | `Alumni_Connect_AI_redesign.html` — supplied as the design attachment for this phase; **not committed to the repository** | CSS custom properties, typography scale, component geometry, component variants, layout rules, screen compositions |
| Android client (this repository) | `android/app/src/main` | Compose implementation of the extracted tokens |

Inspection method: the document's `<style>` block, documented screen sections, inline SVG symbols
and embedded raster data URIs were inspected. The original PNG logo and JPEG campus image were decoded
and copied byte-for-byte into Android's `drawable-nodpi` resources (see §10). Its `<style>` block
declares a single `:root` token block (`ALUMNI CONNECT — DESIGN SYSTEM / Institutional editorial:
ink · bone · brass`), followed by component rules (`.btn`, `.card`, `.inp`, `.st`, `.bar`,
`.tabbar`, …) inspected across the gallery and phone-screen sections, not just the first screen.

Notable properties of the source:

- Fonts are embedded as `@font-face` **WOFF2 data URIs** (IBM Plex Sans Arabic 400/500/600/700,
  IBM Plex Mono 400/500, Noto Naskh Arabic 700). WOFF2 cannot be consumed by Android resources, so
  the **same font families and weights** were obtained from their official repositories as TTF and
  bundled in `res/font` (see §3). The embedded data URIs are still the authority for *which* family
  and weight each token uses.
- Icons are **inline SVG** inside the markup (`.i` = 22 px, stroke 1.6, round caps); only the
  required back arrow is implemented as a separate vector drawable in Phase 0.
- The logo and campus photograph are embedded as raster data URIs, not external files. Their original
  bytes were extracted without redrawing, resizing, cropping, recolouring or recompression.
- No `prefers-color-scheme`, `@media (prefers-color-scheme: dark)` or alternative theme block exists
  in the source: **only a light theme is specified** (§8).
- No spacing custom properties exist; spacing is expressed as literal values inside component rules,
  so the spacing scale in §5 is derived from those recurring literals.

## 2. Colour tokens — exact values

All values are copied from the `:root` block. The CSS variable name is given for traceability.

| Token | CSS variable | HEX | Role in the design | Compose token |
| --- | --- | --- | --- | --- |
| Ink | `--ink` | `#0F2540` | Primary text, headings, dark surfaces | `AppPalette.ink` |
| Ink secondary | `--ink-2` | `#3B4C61` | Secondary body text | `inkSecondary` |
| Ink tertiary | `--ink-3` | `#72849A` | Captions, list subtitles, disabled text | `inkTertiary` |
| Ink quaternary | `--ink-4` | `#A3B1C2` | Placeholders, faint labels, chevrons | `inkQuaternary` |
| Paper | `--paper` | `#F3F6FA` | Screen background | `paper` |
| Paper secondary | `--paper-2` | `#E4EAF2` | Avatars, disabled fills | `paperSecondary` |
| Card | `--card` | `#FFFFFF` | Card and input surfaces | `card` |
| Line | `--line` | `#D7E0EA` | Borders, dividers with emphasis | `line` |
| Line subtle | `--line-2` | `#EAF0F6` | Internal list dividers | `lineSubtle` |
| Brand blue | `--blue` | `#1E5A99` | Primary action, active tab indicator | `primary` |
| Bright blue | `--blue-2` | `#2E86CE` | Highlights on dark surfaces, progress bars | `primaryBright` |
| Blue tint | `--blue-bg` | `#E9F2FA` | Info chip background, focus rings | `primaryContainer` |
| Brass | `--brass` | `#B0822C` | Secondary/accent, counters, rule numbers | `brass` |
| Brass light | `--brass-l` | `#E2C07A` | Brass text on ink surfaces | `brassLight` |
| Brass tint | `--brass-bg` | `rgba(176,130,44,.1)` → `#B0822C` @ 10 % | Warning chip background | `brassContainer` (`0x1AB0822C`) |
| Sage | `--sage` | `#1C7A5E` | Success | `success` |
| Clay | `--clay` | `#BE4A30` | Error, destructive | `error` |
| Sky | `--sky` | `#2C6E9E` | Information | `info` |
| On-ink text | literal in `.cover` | `#EFF4FA` | Primary text on ink surfaces | `onInk` |
| Warm on-ink text | literal in `.metastrip` | `#F5F1E6` | Secondary text on ink | `onInkMuted` |
| Warning text | literal in `.st.warn` | `#7E5F1D` | Brass-tinted chip text | `brassOnContainer` |
| Eyebrow on ink | literal in `.eyebrow` | `#8FC0EA` | Small caps label on dark cover | `brassOnDarkAccent` |

Design inconsistencies found in the source (documented, not silently "fixed"):

- `--sage` is `#1C7A5E` while `.st.ok` uses `rgba(43,106,91,…)` for its border/background. The token
  value is authoritative for text; the chip implements the **same alpha ratios** with the token
  colour, which is a negligible visual difference.
- `--clay` is `#BE4A30` while `.st.bad` uses `rgba(162,77,56,…)`. Same handling as above.
- `.lbl::after` and several dividers use `--line`, `.lrow` uses `--line-2`; both are implemented.

Mapping to Material 3 roles (`AppColorScheme.kt`):

| M3 role | Token |
| --- | --- |
| `primary` / `onPrimary` | `--blue` / `--card` |
| `primaryContainer` / `onPrimaryContainer` | `--blue-bg` / `--blue` |
| `secondary` / `onSecondary` | `--brass` / `--card` |
| `secondaryContainer` / `onSecondaryContainer` | brass tint / `#7E5F1D` |
| `tertiary` / `onTertiary` | `--sky` / `--card` |
| `background` / `onBackground` | `--paper` / `--ink` |
| `surface` / `onSurface` | `--paper` / `--ink` |
| `surfaceVariant` / `onSurfaceVariant` | `--paper-2` / `--ink-3` |
| `outline` / `outlineVariant` | `--line` / `--line-2` |
| `error` / `onError` | `--clay` / `--card` |
| `inverseSurface` / `inverseOnSurface` | `--ink` / `#EFF4FA` |
| `scrim` | `--ink` |

`surface` is `--paper` (not `--card`) deliberately: the design places white cards on a tinted page
background, and that contrast is part of the identity.

## 3. Typography

Families (all bundled as TTF in `app/src/main/res/font`, licences in `android/licenses/`):

| Design variable | Family | Bundled files | Licence |
| --- | --- | --- | --- |
| `--sans` | IBM Plex Sans Arabic | Regular 400, Medium 500, SemiBold 600, Bold 700 | SIL OFL 1.1 (`licenses/IBM_PLEX_OFL.txt`) |
| `--mono` | IBM Plex Mono | Regular 400, Medium 500 | SIL OFL 1.1 (`licenses/IBM_PLEX_OFL.txt`) |
| `--naskh` | Noto Naskh Arabic | Bold 700 | SIL OFL 1.1 (`licenses/NOTO_NASKH_ARABIC_OFL.txt`) |

Scale (from `.sp-1` … `.sp-6`, `.h1s`, `.h2s`, `.card .ct`, `.lede`, `.btn`, `.flabel`):

| Design rule | Design size / line-height | Compose typography role |
| --- | --- | --- |
| `.sp-1` | naskh 700 · 30 px / 1.35 | `displayLarge` (30 sp / 40.5 sp) |
| section head `h2` | naskh 700 · 27 px / 1.3 | `displayMedium` (27 sp / 35 sp) |
| `.h1s` screen title | sans 700 · 23 px / 1.35, letter-spacing −0.01em | `headlineLarge` (23 sp / 31 sp) |
| `.sp-2` | sans 700 · 22 px / 1.35, −0.01em | `headlineMedium` |
| `.sp-3` | sans 600 · 17 px / 1.4 | `headlineSmall` |
| `.bar h3` | sans 600 · 16 px / 1.4 | `titleLarge` |
| `.card .ct` | sans 600 · 14 px / 1.45 | `titleMedium` |
| `.lrow .t` | sans 600 · 13.5 px / 1.4 | `titleSmall` |
| body | sans 400 · 15 px / 1.7 | `bodyLarge` |
| `.sp-4` | sans 400 · 14 px / 1.7 | `bodyMedium` |
| `.lede` / `.sp-5` | sans 400 · 12.5 px / 1.7 (11.5 / 1.6) | `bodySmall` |
| `.btn` | sans 600 · 13.5 px / 1 | `labelLarge` |
| `.flabel` | sans 600 · 11.5 px | `labelMedium` |
| `.sp-6` | mono 400 · 10 px / 0.16em | `labelSmall` |
| `.eyebrow`, `.mono`, `.metric b`, `.stats b` | mono, various | `AppTextStyles.eyebrow` / `.mono` / `.metric` / `.stat` |
| `.lede` | sans 12.5 px / 1.7 | `AppTextStyles.lede` |

Material 3 exposes 15 text roles, so the four mono/number styles that have no M3 equivalent live in
`AppTextStyles`. `lineHeightStyle` is centred with no trim, matching CSS line-box behaviour for Arabic.

## 4. Shapes

| Design variable | Value | Usage in design | Compose |
| --- | --- | --- | --- |
| `--r1` | 4 px | Status chips, counters | `AppRadius.extraSmall`, M3 `extraSmall` |
| `--r2` | 10 px | Buttons, inputs, segmented control | `AppRadius.small`, M3 `small` |
| `--r3` | 14 px | Cards, sheets | `AppRadius.medium`, M3 `medium` |
| `--r4` | 22 px | Large panels, dialogs | `AppRadius.large`, M3 `large` / `extraLarge` |
| literal | 3 px | Small badge / `.rules li::before` | `AppRadius.badge` |
| literal | 7 px | `.btn.sm` | `AppRadius.smallButton` |
| literal | 9 px | `.seg` segmented control | `AppRadius.segmented` |
| literal | 11 px | `.ava.sq` square avatar | `AppRadius.avatarSquare` |
| literal | 50 % | `.ava` circular avatar, `.ibtn` icon button | not a token — use `CircleShape` |
| literal | 30 px | Phone frame (presentation only, not app UI) | **not implemented** |

## 5. Spacing scale

Derived from recurring literals in the design (there are no spacing variables). Every step below is a
value that actually appears in the source.

| Token | Value | Where it appears |
| --- | --- | --- |
| `xxs` | 2 dp | `.st` icon gap |
| `xs` | 4 dp | `.btn` small vertical rhythm |
| `sm` | 6 dp | `.bar` gap between back icon and title |
| `md` | 8 dp | `.inp` icon gap, `.btnrow` gap is 10 |
| `smPlus` | 10 dp | `.btnrow` gap |
| `mdPlus` | 12 dp | `.bar` padding, `.inp` horizontal padding |
| `lg` | 14 dp | `.card` padding, `.sp` row padding |
| `lgPlus` | 16 dp | `.sec-head` gap, `.bar` start padding |
| `xl` | 18 dp | `.btn` horizontal padding |
| `screenGutter` | 20 dp | `.bd` horizontal padding (screen content gutter) |
| `grid` | 22 dp | `.grid3` gap |
| `xlPlus` | 26 dp | `.metastrip` gap |
| `sectionGap` | 34 dp | `.sec-head` bottom margin |
| `xxl` | 48 dp | `.metastrip` top margin |
| `sectionStart` | 72 dp | `.sec` top padding |

Component dimensions (`AppDimens`): button height 46 dp (`.btn`), small button 32 dp (`.btn.sm`),
input height 45 dp (`.inp`), top bar 54 dp (`.bar`), top-bar icon 21 dp, general icon 22 dp, chevron
15 dp, avatar 40/66/30 dp (`.ava`, `.lg`, `.sm`), border 1 dp (`--line` usages), progress track 4 dp
(`.prog`), minimum touch target 48 dp (Android platform requirement — larger than the small button,
which is why `AppButton` is built on `Row` + `clickable` rather than Material `Button`).

## 6. Elevation

The design uses two layered CSS shadows:

- `--sh: 0 1px 2px rgba(15,37,64,.05), 0 18px 34px -24px rgba(15,37,64,.4)`
- `--sh-sheet: 0 -18px 44px -26px rgba(15,37,64,.5)`

Compose cannot apply two shadows to one node, and CSS blur/spread do not map exactly. The tokens are
**documented approximations** of the visual result, not confirmed source values:

- `AppElevation.card = 6.dp` — approximation of `--sh`
- `AppElevation.sheet = 18.dp` — approximation of `--sh-sheet`
- `AppElevation.none = 0.dp`

## 7. Components implemented

All in `com.alumniconnect.ai.core.designsystem.component`.

| Component | Design rules | Notes |
| --- | --- | --- |
| `AppButton` | `.btn`, `.pri`, `.brass`, `.sec`, `.ghost`, `.danger`, `.dis`, `.sm`, `.block` | Variants `Primary`, `Secondary`, `Brass`, `Ghost`, `Danger`; sizes `Regular`, `Small`; `fillMaxWidth` = `.block`; disabled state = `.dis` |
| `AppTextField` | `.field`, `.flabel`, `.inp`, `.inp.on`, `.inp.err`, `.hint`, `.errmsg` | 45 dp height, 10 dp radius, blue focus border, clay error border, optional label, error text |
| `AppCard` | `.card`, `.card.ink` | Surface / Ink variants, optional title and subtitle, optional click |
| `AppTopBar` | `.bar`, `.bar.rule`, `.ibtn` | 54 dp, auto-mirrored back icon, optional divider, actions slot |
| `AppStatusChip` | `.st`, `.st.ok`, `.st.warn`, `.st.bad`, `.st.info`, `.st.ink` | Tones `Neutral`, `Success`, `Warning`, `Error`, `Info`, `Ink` |
| `AppLoadingIndicator` | `.spinner` equivalents | Thin 2 dp indicator in `primary` |
| `AppErrorView` | error composition across screens | Takes a technical `AppError`, renders the localised message plus optional retry |
| `AppEmptyState` | empty compositions across screens | Title, description, optional action and icon slot |
| `AppIconContainer` | `.ava`, icon containers | Shared size/shape/tint container for icons and monograms |

Not implemented on purpose: `AppTopBar` variants that do not exist as rules in the design (large
collapsing headers, bottom navigation bar `.tabbar`, segmented control `.seg`, lists `.lrow`). Those
belong to the feature phases that consume them; the tokens they need already exist.

Compose previews: `DesignSystemPreviews.kt` renders buttons, cards, chips, field, top bar, empty and
error states in **Arabic RTL and English LTR** so the theme can be reviewed without building screens.

One development-only screen renders the whole identity on a device: `DesignSystemShowcase`
(`feature/designsystem`) shows every brand colour, the typography roles, the shared components and both
directions side by side. It is registered at `debug/design-system` only when `BuildConfig.DEBUG` is true
and is absent from the release navigation graph; it is a technical verification surface, not a product screen.

## 8. Light and dark themes

The approved design specifies **light only**. Therefore:

- `AlumniConnectTheme` always applies `AlumniLightPalette`; there is no invented dark brand palette.
- The architecture is ready for dark mode: `AppPalette` is a data class provided through
  `LocalAppPalette` (static composition local), and `AppPalette.toColorScheme()` is the single mapping
  point. Adding an approved dark palette requires adding one palette value and selecting it in
  `AlumniConnectTheme`.
- The previous scaffold called `isSystemInDarkTheme()` and fell back to Material's default dark
  colours, which was **not** part of the approved identity; that behaviour was removed.

## 9. RTL and LTR rules

- Layout direction comes from the selected language, not the device: `AppLocalization` provides
  `LocalLayoutDirection` (`ar` → RTL, `en` → LTR).
- Documents use `start`/`end` and direction-aware padding only; no `left`/`right` assumptions.
- The back chevron is a vector drawable with `android:autoMirrored="true"`; it flips automatically.
- Text alignment is start-aligned by default; centred text uses `TextAlign.Center` explicitly.
- Numeric and code-like text uses the mono family with `direction: ltr` in the design; the
  `AppTextStyles.mono` style keeps LTR content readable through Compose's bidi handling, and future
  screens may wrap such text in `LocalLayoutDirection` overrides when a value must stay LTR.
- Material 3 components used here (Surface, CircularProgressIndicator, HorizontalDivider) are
  direction-agnostic and inherit the provided layout direction.

## 10. Icons and imagery

- The design's icons are inline SVG symbols; no icon files exist in the source. Phase 0 adds only the
  direction-aware back arrow (`res/drawable/ic_arrow_back.xml`), because it is required by the shared
  top bar. Future features should add each remaining icon as a vector drawable traced from the
  approved SVG paths rather than substituting an icon pack.
- The two embedded brand images have been extracted byte-for-byte from the approved HTML and added to
  `android/app/src/main/res/drawable-nodpi/`:

  | Resource | Original format | Original dimensions | SHA-256 |
  | --- | --- | --- | --- |
  | `alumni_connect_logo.png` | PNG / RGBA | 182 × 154 px | `de0406a11cc9d6bbd0b7b34417bb0e8f896017ac3f8df75b2fc3b79e526f5550` |
  | `alumni_connect_campus.jpg` | JPEG / RGB | 860 × 342 px | `2cd52c82c0a4ee0e623018b4d493859a812c254d0f9787f650270ba02bf1c139` |

  The resources preserve the source bytes and can be referenced as
  `R.drawable.alumni_connect_logo` and `R.drawable.alumni_connect_campus`. Phase 0 does not create
  a splash or product screen, so it packages the source assets without introducing an unapproved UI.

## 11. Uncertain or missing specifications

| Item | Status |
| --- | --- |
| Dark palette | Not specified. Not invented. |
| Elevation values | CSS shadows are layered; Compose tokens are documented approximations. |
| Spacing scale names | Derived from literals; the source has no spacing variables. |
| Icon set | Only inline SVG exists; not extracted as files. |
| Logo asset | Original embedded PNG extracted byte-for-byte into `drawable-nodpi`; no Phase 0 splash/product screen added. |
| Noto Naskh Arabic weights other than 700 | Not referenced by the design; only Bold is bundled. |
| Focus ring / press states | `.inp.on` defines focus; press/ripple states are not specified, so Material ripple is kept. |
| Screen-level layout measurements (phone frame 375×812) | Presentation artefact of the HTML gallery, not an app token. |
| Press / ripple states | Not specified; Material ripple is used. |
| `BasicTextField` API | The current Compose release deprecates the value-based overload used by `AppTextField` in favour of the state-based `TextFieldState` API. The value-based overload is kept for stable hoisted-state composition; migration is a follow-up when feature screens start using it. |

## 12. Where the tokens live

```
android/app/src/main/java/com/alumniconnect/ai/core/designsystem/
├── token/
│   ├── AppPalette.kt        # exact brand colours
│   ├── AppColorScheme.kt    # palette → Material 3 roles
│   ├── AppTypography.kt     # font families, M3 roles, extra text styles
│   ├── AppShapes.kt         # radii + M3 shapes
│   ├── AppSpacing.kt        # spacing scale
│   ├── AppDimens.kt         # component sizes
│   ├── AppElevation.kt      # shadow approximations
│   └── LocalAppPalette.kt   # composition local
├── component/               # shared components listed in §7
└── DesignSystemPreviews.kt  # previews in both directions
```

Rule for future screens: use `MaterialTheme.colorScheme`, `MaterialTheme.typography` or
`LocalAppPalette.current`; do not write `Color(0xFF…)`, raw `sp` sizes or `dp` radii inside feature
code.
