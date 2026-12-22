# Shared interaction contract

The same action uses the same control, label, touch target and exit behavior across modules. Content and semantic colors remain module-specific.

## Rules

- Search: a 56 dp rounded field, magnifier, contextual hint, live filtering and a 48 dp clear action. Clear preserves focus; the Search key dismisses the keyboard. Back retains Android keyboard behavior.
- Editing: a persistent field label, common outline/focus treatment, unchanged input purpose and validation. Single-line Done clears focus; multiline Return remains available.
- Secondary actions: the same stroke icons and 48 dp targets for edit, clear, settings and delete. Selected tabs/chips expose selection semantics.
- Navigation: subpages use a title and system Back, preserving the title-only convention. A nested editor handles its own exit before its parent.
- Draft exit: clean exits immediately; dirty asks Discard / Keep editing; pending save remains open. Successful save completes directly. Close, Back and registered sheet dismiss paths use the same request.
- Row shortcuts: left edits, right requests deletion. Rows snap back; data changes only through the callback. Screen-reader custom actions provide equivalent access. Ordinary taps keep their original meaning.
- Destructive confirmation: a named action, object context and Cancel. Never delete merely because the row crossed a swipe threshold.
- Settings that apply immediately remain immediate. Notes retain their existing quick-capture autosave and now explicitly explain it; switching category saves in the original category.

## Applied coverage

Shared ModuleUi controls affect all their callers. Every general OutlinedTextField and all discovered search variants now use these controls, including Apps, widget picker, Exercise, ingredients, settings, reminders and friction inputs. Specialized numerical/chart/biometric controls retain their purpose-specific implementation.

The shared exit guard is applied to library editing, routine editing, finance entries, budget settings, recipe and ingredient editing, and launcher settings. Finance entry sheets and food nested editors route dismissal to the same guard. Existing immediate controls and other specialized editors are not claimed as migrated to draft semantics.

Shared row actions are used by finance movements and the exercise library. Shared destructive confirmation also covers notes, recipes and inline personal records. Icon wrappers in finance, Apps and settings delegate to the same action control.

## Validation

Unit checks cover clean, dirty and pending-save exit decisions. DebugInteractionPreview is an isolated native fixture with no repositories. Test search/clear, keyboard, edit/close, keep/discard, save, swipe and confirmation there. This verifies shared components; it does not prove every screen or device configuration.

## Registration and semantic color refinement

Finance and Food use the same `RegisterButton` (56 dp blue circle, single plus, press feedback) and `CommitButton` (labeled teal confirmation, 56 dp minimum height, explicit disabled state). Recipe registration now selects before confirming, matching ingredient and finance registration. Recipe photos, ingredient quantities, live nutrition totals, finance validation and detailed controls remain in place.

Action colors are blue for creation, teal for confirmation, light blue for editing and pink-red for destructive actions. Neutral labels use slate instead of the old cream fallback. Data keeps its own meaning: expense amber, income teal, withdrawal blue; calories amber, protein green and fiber sky blue.

The earlier `visual-evidence.json` describes the previous revision and is not current evidence for this refinement. The separate action refinement receipt records the current scope and verification limitations.
