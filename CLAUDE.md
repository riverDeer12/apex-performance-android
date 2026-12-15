# Notes for Claude

## Workflow
1. Before starting any work, `git checkout production && git pull origin production --ff-only`
   so the change is made on the latest code (no need for the user to ask). Then make the change
   starting from `production`.

## Branches cleanup
- Always delete branches that are already merged into `production` or no longer needed,
  locally and on GitHub, without being asked (after merging a PR, delete its branch).
- Never delete `production`.
- A merged branch (`git branch -r --merged origin/production`) is safe to delete; an unmerged
  one only when it is clearly obsolete. If unsure, or it may still be in use (e.g. the
  `store-status` branch the store-status workflow writes to), ask first.
- Report which branches were deleted.

## Release notes (`release-notes.txt`)
- Written in Croatian, for the testers on Google Play: the Play Store shows it as What's New
  (at most 500 characters).
- Only say what is new or fixed in this version. Don't mention the iOS/iPhone app or
  that a feature was ported from it.

## Status projekta (STATUS.md)

`STATUS.md` u korijenu repozitorija je kratki pregled stanja projekta. Iz njega se puni vlasnikov dashboard svih projekata.

- Na kraju svake sesije u kojoj si nešto promijenio ažuriraj `STATUS.md` i stavi ga u isti commit ili PR kao i samu promjenu.
- Ažuriraj: **Verzija**, **Zadnje ažurirano** (današnji datum), **Zadnje isporučeno** (najnovije gore, s datumom, najviše 6 stavki, starije briši) i **Čeka** (što je otvoreno i na kome: na tebi, na klijentu, na App Storeu ili Google Playu…).
- **Status** je jedno od: Aktivan, Čeka, Miruje, Gotov.
- **Klijent** mijenjaj samo kad znaš da se promijenio dogovor ili komunikacija. Ne izmišljaj; ako nešto ne znaš, ostavi kako je.
- Piši kratko i na hrvatskom, jedna stavka u jednom retku. Bez tajni, ključeva, lozinki i osobnih podataka (osim imena kontakt osobe).
