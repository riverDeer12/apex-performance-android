# Status projekta

> Ovu datoteku ažurira Claude Code na kraju svake sesije (pravila su u `CLAUDE.md`). Iz nje se puni dashboard svih projekata.

- **Projekt:** Apex Performance – Android
- **Klijent:** Apex Performance (fitness studio)
- **Status:** Aktivan
- **Verzija:** 1.55 (54)
- **Zadnje ažurirano:** 2026-12-25

## Zadnje isporučeno
- 2026-12-25 Trening pokazuje tko ga je napravio, pokrenuo, završio i označio odrađenim; oznaka „Nije spremio trener”; stanje riječima u popisima; „Prijavljeni ste kao …” i „Vodi: …” u sesiji; za sljedeću verziju
- 2026-12-25 Započni, Završi i Poništi vrijeme na treningu sesije pitaju s popisom klijenata, Poništi za Započni i Završi; obavijest „Završi sesiju (N)” i Poništi nakon završetka; za sljedeću verziju
- 2026-12-24 Sesija počinje tek gumbom Započni (s potvrdom), ne upisom naziva; kasno dodan klijent počinje kad je dodan; spremanje u pozadini ne šalje obavijest klijentu; za sljedeću verziju
- 2026-12-23 Na Googleovim testnim uređajima (pre-launch report, Firebase Test Lab) aplikacija radi s demo podacima i ne šalje ništa na API; za sljedeću verziju
- 2026-12-23 Spremanje sesije s novim treninzima prvo pita i navodi svakog klijenta i što se sprema (počinje sada, završen, vrijeme sesije); za sljedeću verziju
- 2026-12-22 1.54 (53): ispravak sesije treninga (dodani klijent se ne sprema i ne pokreće sam); na interno i zatvoreno testiranje

## Čeka
- Potvrda prije spremanja sesije, Započni sesiju, potvrde i Poništi za vrijeme treninga te demo podaci na Googleovim testnim uređajima su u kodu, nisu u izdanju: idu u sljedeću verziju (izdanje na vlasniku).
- Play Console i App Store Connect: prijavu za recenziju zamijeniti demo računom umjesto superadmina, zatim promijeniti lozinku superadmina (na vlasniku).
- 1.54 je na internom i zatvorenom testiranju na Google Playu; za objavu u produkciji treba dovoljno testera (na vlasniku).

## Klijent
- Aplikacija je u stvarnoj upotrebi (termini, krediti i prijave klijenata).
- Zadaci i zahtjevi vode se u Todoistu, sekcija Apex Performance.
