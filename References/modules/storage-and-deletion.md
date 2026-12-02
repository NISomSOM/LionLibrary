# Module: storage and deletion

**Scope:** SAF folder access and grants, missing-file reconciliation, and the explicit Delete from device feature with its safety contracts and attack surface.
**Read this when:** you touch `data/storage/`, folder pickers, `SafMediaDeletionRepository`, `DeletionPresenter`, or anything that could remove rows or files.

This replaces `docs/DELETION_SAFETY.md` (merged here on 2026-11-23) and AGENT.md section 17.
Code: `app/src/main/java/com/singam/lionlibrary/data/storage/` (`LibraryReconciler.kt`, `LibraryMutationGate.kt`,
`SafLibraryDocuments.kt`, `LibraryDocuments.kt`, `SafFolderAccessRepository.kt`, `ProgressMerge.kt`),
`data/repository/SafMediaDeletionRepository.kt`, `domain/model/DeletionSafety.kt`,
`domain/model/FolderGrantPolicy.kt`, `presentation/common/DeletionPresenter.kt`, `presentation/components/DeletionDialog.kt`.

## SAF access

- Tree URIs need persistable permission. Revoked grants, missing SD cards and provider failures are visible recovery states.
- A restored URI string is not a restored permission; after a backup restore the user re-picks folders.
- Replacing a root in Settings saves the new root, then releases the old grant unless the new or the
  other root is the same tree or nested in it (`FolderGrantPolicy`: nesting recognised for `volume:path`
  IDs; opaque IDs count as not nested). Only held grants are released; failures keep them.
- The folder picker helper is `util/FolderPickerHelper.kt`.

## Reconciliation (scan-time cleanup)

`LibraryReconciler` runs under the shared `LibraryMutationGate` at the start of each scan. It removes a
file's catalog and progress rows only when **both** a complete inventory of a configured root and an
exact missing-document probe prove it is gone. Empty healthy roots are reconciled. Revoked, offline,
loading, null or failed inventories, and unconfigured roots, keep every row. Missing episodes also prune
their now-empty seasons and shows. Surviving IDs, watchlists and progress stay. **Scanning never deletes files or artwork.**

## Delete from device

Offered in: the long-press preview on Home (shelves and hero) and Library, the Jump Back In options
sheet, and the Details episode menu (appended to the existing actions).

- Movie (including anime films) or episode: deletes exactly one video file; neighbours and sidecars stay.
- Show: deletes its validated direct child folder of Shows with everything inside. The dialog title states deletion is permanent and the body shows the show name and exact folder path.
- Combined-episode file: indivisible; the dialog warns about the whole episode range.
- Refused: unknown metadata, read-only targets, loose show files, multiple source folders, shared indexed
  content, unindexed videos, either configured root (including a root nested inside the target).
- Document IDs are opaque: names and URI prefixes never establish ancestry.

Flow: `SafMediaDeletionRepository` issues an in-memory single-use token and the exact root-relative
path. Confirming rebuilds the plan and compares roots, ownership, verified ancestry, contents, flags,
sizes and modification metadata; any change needs a new preview. Then **one**
`DocumentsContract.deleteDocument` call, never a retry on a parent or root. Provider false/throw/partial
deletion triggers conservative reconciliation and a failure message. Once native deletion starts,
cancellation can't skip reconciliation. `DeletionPresenter` guards preview, cancel and double confirm.
A late player progress write checks parent/episode existence transactionally, so deleted history isn't recreated.

Limits: SAF and Room can't share one atomic transaction. Process death, an unreliable provider or an
external replacement after validation can't be fully excluded; a later rescan recovers proven-missing rows.
Provider flags and timestamps are verification inputs, not an atomic versioned delete. Loading cursors
are rejected; a null listing is never "empty"; the exact-document probe handles providers that turn
FileNotFound into a null cursor by opening that same document.
References: Android [DocumentsContract](https://developer.android.com/reference/android/provider/DocumentsContract) and its [Document flags/metadata](https://developer.android.com/reference/android/provider/DocumentsContract.Document).

## Regression attack surface (recorded 2026-10-17; test against all of it)

- Empty healthy root after external deletion vs revoked, offline, loading, null or failed listings.
  Unconfigured roots untouched.
- Keep sibling movies/episodes, IDs, watchlists and history. Removing the last episode removes its empty season/show; combined files are their whole range.
- Opaque IDs, Unicode names, prefix-colliding siblings, cycles, wrapper folders, seasons split across folders, files directly in Shows.
- Never delete a root, a movie's parent folder, a folder containing another root/show/movie, an unindexed video, or a read-only target.
- Files added/replaced, roots/permissions/ownership changed while confirming; forged, replayed or duplicate tokens. Revalidate before the one native call.
- Provider false/throw/partial deletion: no parent fallback; reconcile only proven-missing rows; report failure. Cancellation after the native call must still clean up.
- Scan/delete overlap and late progress writes must not resurrect rows.
- UI: preview, cancel, double confirm, visible exact path, permanent-deletion and combined-episode warnings; episode menu keeps its actions.

Test rules: policy and presenter tests are in-memory with test dispatchers. Room/provider tests are
instrumented, on an isolated emulator with synthetic documents. **Never use real customer videos as deletion fixtures.**
Tests: `DeletionSafetyTest`, `DeletionPresenterTest`, `FolderGrantPolicyTest`, `ProgressMergeTest`,
`ProviderErrorPresenceTest`; instrumented `DeletionIntegrationTest`, `SafDeletionProviderTest`, `DeletionUiTest`.
Physical-device font-scale and provider checks are on the release list ([release.md](release.md)).

Last verified: 2026-11-30 for the show-folder confirmation copy. Deletion baseline: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: instrumented deletion tests (not run).
