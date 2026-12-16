# Notes for Claude

## Workflow
1. Before starting any work, `git checkout production && git pull origin production --ff-only`
   so the change is made on the latest code (no need for the user to ask). Then make the change
   starting from `production`.

2. Push every change as soon as it is done: commit it (with `STATUS.md`), push the branch, open a PR
   into `production` and merge it once its checks pass, without asking. Don't leave a change only in the
   local checkout and don't hold it back to batch with later work. A change that doesn't build or fails tests
   isn't done: fix it first. Google Play releases still run only when asked.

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
