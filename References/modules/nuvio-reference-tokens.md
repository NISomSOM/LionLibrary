# Module: Nuvio reference tokens

**Scope:** the raw token block (Nuvio 0.5.8-beta colours, typography roles, spacing and component values) that opened the original design reference.
**Read this when:** you need an exact Nuvio value for a comparison. These are not LionLibrary values; ours are in `ui/theme/` and [ui-design.md](ui-design.md).

```yaml
name: LionLibrary — Nuvio UI reference
description: Observed Nuvio 0.5.8-beta reference with a separate LionLibrary implementation record.
colors:
  reference-accent: "#FB8C00"
  reference-accent-strong: "#EF6C00"
  reference-background: "#000000"
  reference-surface: "#1E1A1A"
  reference-input: "#24201A"
  reference-text: "#F5F7F8"
  reference-text-secondary: "#B8BEC5"
  reference-text-muted: "#969CA3"
  reference-text-inverse: "#111111"
  reference-outline: "#252A2A"
  reference-focus: "#FFA726"
  reference-danger: "#E36A8A"
typography:
  page:
    fontFamily: "JetBrains Sans"
    fontSize: "38sp"
    fontWeight: 700
    lineHeight: "42sp"
    letterSpacing: "-1.2sp"
  headline:
    fontFamily: "JetBrains Sans"
    fontSize: "26sp"
    fontWeight: 600
    lineHeight: "30sp"
    letterSpacing: "-0.8sp"
  shelf-title:
    fontFamily: "JetBrains Sans"
    fontSize: "18sp"
    fontWeight: 600
    lineHeight: "24sp"
  detail-section:
    fontFamily: "JetBrains Sans"
    fontSize: "20sp"
    fontWeight: 600
    lineHeight: "24sp"
  title:
    fontFamily: "JetBrains Sans"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "20sp"
  hero-action:
    fontFamily: "JetBrains Sans"
    fontSize: "16sp"
    fontWeight: 700
    lineHeight: "20sp"
  body:
    fontFamily: "JetBrains Sans"
    fontSize: "15sp"
    fontWeight: 400
    lineHeight: "22sp"
  caption:
    fontFamily: "JetBrains Sans"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "20sp"
  action:
    fontFamily: "JetBrains Sans"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "18sp"
  section-label:
    fontFamily: "JetBrains Sans"
    fontSize: "12sp"
    fontWeight: 600
    lineHeight: "14sp"
    letterSpacing: "0.8sp"
rounded:
  poster: "12dp"
  control: "12dp"
  button: "16dp"
  library-chip: "18dp"
  surface: "24dp"
  modal: "28dp"
  pill: "999dp"
spacing:
  tight: "4dp"
  caption: "6dp"
  control: "8dp"
  header-to-shelf: "10dp"
  list: "12dp"
  rail: "14dp"
  screen: "16dp"
  detail-screen: "18dp"
  modal: "20dp"
  section: "24dp"
components:
  hero-action:
    backgroundColor: "{colors.reference-text}"
    textColor: "{colors.reference-background}"
    rounded: "{rounded.pill}"
    padding: "12dp 28dp"
    typography: "{typography.hero-action}"
  input:
    backgroundColor: "{colors.reference-input}"
    textColor: "{colors.reference-text}"
    rounded: "{rounded.control}"
    typography: "{typography.body}"
  dropdown:
    backgroundColor: "{colors.reference-surface}"
    textColor: "{colors.reference-text}"
    rounded: "{rounded.control}"
    padding: "8dp 12dp"
    typography: "{typography.action}"
  poster:
    rounded: "{rounded.poster}"
    width: "126dp"
  detail-action:
    backgroundColor: "{colors.reference-text}"
    textColor: "{colors.reference-background}"
    rounded: "{rounded.pill}"
    height: "52dp"
  settings-row:
    backgroundColor: "{colors.reference-surface}"
    textColor: "{colors.reference-text}"
    padding: "14dp 16dp"
    typography: "{typography.body}"
```

Last verified: 2026-11-23 (moved from the archived design reference; values as observed on 2026-10-11). UNVERIFIED: not re-checked against Nuvio.
