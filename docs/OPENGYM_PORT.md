# OpenGym Port Comparison (`github.com/DuarteSantos8/openGym`)

This app re-implements selected behaviors inspired by OpenGym (AGPL-3.0) in our native Kotlin/Compose + Web PWA stack **without copying any exercise media/images/videos** and **without modifying Suraj's locked exercise routine**.

| Feature | OpenGym Behaviour | Suraj Routine V6.4 Implementation | Skipped / Notes |
|---|---|---|---|
| **Auto-end on inactivity** | Tracks `lastActivityAt`; ends session after quiet spell saving `endTime = lastActivityAt + lastRestSeconds` with `Reopen` button | Implemented via `recordWorkoutActivity(date, restSec)`, `checkAutoEndWorkout()` on open + `AlarmManager` 60m check (`30/45/60/90` setting). Reopen excludes idle gap. | — |
| **Workout Complete Modal** | Summary card with title, duration, volume, sets, PRs, muscle map, and Share trigger | Implemented in `WorkoutCompleteDialog` (Compose) & Web modal with animated number count-up, PR badges, auto-end notice + Reopen, BodyMap pair, and Share trigger. | — |
| **Share Workout Card** | Multi-layout PNG card export (Classic, Photo, Lifts, Sticker, All sets) with toggles & gallery photo background | Implemented in `WorkoutShareCard.kt` rendering `1080×1920` (and `1080×1080` Classic) PNG to cache + Android Share Sheet; transparent PNG Sticker tab. | No external cloud upload of share cards. |
| **Muscle Map (Trained / Recovery / Planned)** | Front/back SVG region highlighting by sets trained/planned | Existing `BodyMap.kt` / `MuscleEngine.kt` fixed to count **whole sets** (`abs = 33`, `side-delts = 14`, `rear-delts = 12`, `upper-chest = 13`) + `Close Grip Bench Press` mapping added. | Uses our own `body_paths.json` vectors, not OpenGym media. |
| **PR Detection & e1RM** | Detects weight PR, rep PR, and Epley e1RM PR with badge/toast | Implemented in `PlanEngine.estimate1RM` + `RoutineRepository` PR tracking across historical dates. | — |
| **Barbell Plate Math** | Calculates per-side plate breakdown on 20 kg bar | Implemented in `PlanEngine.calculatePlatesPerSide` with configurable plate list (`1.25/2.5/5/10/20` default). | — |
| **Progression Suggestions** | Suggests next weight when top of rep range met at target RIR | Suggestion-only pill (`Move up +1 step` / `Step back after 2 misses`). Never auto-mutates the locked plan. | — |
| **Rest Timer & Sounds** | Chime/beep on end, +15/-15s, skip, shade controls, haptic toggle | Existing `RestTimerService` extended with per-sound toggles, haptics, and completion chime. | No OpenGym audio assets copied. |
| **Year Heatmap & Weight Chart** | Calendar heatmap + bodyweight line chart | Fixed `UNLOGGED` state (grey-hatched, excluded from silent `MISSED`) + streak ignores Sundays/deload + 7-day moving average weight/waist charts. | — |
| **Importers** | Import from Strong/Hevy/FitNotes CSV | Deliberately skipped per Section 8.4 ("Imports are NOT needed"). | Out of scope. |

