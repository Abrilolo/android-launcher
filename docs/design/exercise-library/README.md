# Exercise library and muscle zoom

## Design contract

References: user-supplied Biblioteca (780 x 2010), exercise detail and new-exercise images (780 x 2120). Preserve black surfaces, outlined sections, clear type and the existing four-destination exercise dock. Adapt to Android rather than copying iOS chrome.

Color roles: blue for muscle selection and primary actions, cyan for equipment, muted violet for group, periwinkle for measurement, green for instructions, teal for recorded progress. Color is always accompanied by text.

Navigation: Exercise > Library > Detail > Edit; Library > New; Plan > Add > New uses the same editor. Back from a changed editor asks before discarding. Search and muscle filters remain while a detail is open. Save is acknowledged before dismissal; errors retain the draft.

Zoom: an isolated full-screen dialog; front/back, 1–4x pinch zoom, pan, explicit zoom buttons and reset. Only the body scales. Text-based muscle selection is an alternative in the editor.

Data: records use exercise:<id> in the existing backed-up guided_exercise_records table. Existing custom routine items are included without rewriting their records. Routine items carry a snapshot of muscle targets; historical IDs and set logs are unchanged. Progress is derived from recorded sets, never seeded with demo values.

## Verification scope

Compile and unit tests; library list/search/filter, detail empty/progress states, new exercise validation, regional selection and cycling, zoomed selection, persistence through routine serialization, and keyboard/Back behavior. Native verification results belong in visual-evidence.json.
