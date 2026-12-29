# Status projekta

> Ovu datoteku ažurira Claude Code na kraju svake sesije (pravila su u `CLAUDE.md`). Iz nje se puni dashboard svih projekata.

- **Projekt:** Apex Performance – Android
- **Klijent:** Apex Performance (fitness studio)
- **Status:** Aktivan
- **Verzija:** 1.59 (58)
- **Zadnje ažurirano:** 2026-12-29

## Zadnje isporučeno
- 2026-12-29 Nakon spremanja treninga poruka o kreditu klijenta (skinut 1, ostalo N; nije skinut i zašto; nema kredita), za sesiju jedna poruka s klijentima; brisanje javlja vraćen kredit; za sljedeću verziju
- 2026-12-29 1.59 (58): poruka „Klijent nema dovoljno kredita.” umjesto šifre 1306; na interno i zatvoreno testiranje
- 2026-12-29 Greška 1306 (API: klijent nema dovoljno kredita) prevedena: „Klijent nema dovoljno kredita.” umjesto šifre pri odobravanju termina i zahtjeva; za sljedeću verziju
- 2026-12-28 1.58 (57): pristupačnost (prekidači s nazivom za TalkBack, veliki font bez preklapanja); na interno i zatvoreno testiranje
- 2026-12-28 Pristupačnost: prekidači s nazivom za TalkBack; uz veliki font kartica sljedećeg treninga, Zaboravljena lozinka, Moj paket i vremena termina bez preklapanja i rezanja; za sljedeću verziju
- 2026-12-26 1.57 (56): trening s klijentima današnjeg termina, TalkBack oznake; na interno i zatvoreno testiranje

## Čeka
- Poruka o kreditu pri spremanju treninga radi kad je API s kreditom treninga na produkciji (sada na testu; produkcija uz odobrenje vlasnika).
- 1.59 (58) na internom i zatvorenom testiranju (sesija, Završi sesiju (N), potpis i stanje treninga, sesija iz termina, poruka za grešku 1306); za objavu u produkciji treba dovoljno testera (na vlasniku).
- Play Console i App Store Connect: prijavu za recenziju zamijeniti demo računom umjesto superadmina, zatim promijeniti lozinku superadmina (na vlasniku).

## Klijent
- Aplikacija je u stvarnoj upotrebi (termini, krediti i prijave klijenata).
- Zadaci i zahtjevi vode se u Todoistu, sekcija Apex Performance.
