# Apex Performance – Android: tehnička dokumentacija

Tehnički pregled Android aplikacije Apex Performance (Kotlin + Jetpack Compose). Upute za build, potpisivanje i objavu na Google Playu detaljno su u [`README.md`](../README.md); ovdje su sažete i povezane s ostatkom sustava. Upute za korisnike su u [`KORISNICKI_PRIRUCNIK.md`](KORISNICKI_PRIRUCNIK.md).

## Sadržaj

1. [Pregled](#1-pregled)
2. [Arhitektura](#2-arhitektura)
3. [Podatkovni model](#3-podatkovni-model)
4. [Moduli](#4-moduli)
5. [Obavijesti, pozadinski poslovi i integracije](#5-obavijesti-pozadinski-poslovi-i-integracije)
6. [Konfiguracija](#6-konfiguracija)
7. [Build, CI i objava](#7-build-ci-i-objava)
8. [Testovi](#8-testovi)
9. [Poznata ograničenja i nalazi](#9-poznata-ograničenja-i-nalazi)

---

## 1. Pregled

**Namjena.** Mobilna aplikacija studija za personalne treninge Apex Performance: klijenti rezerviraju termine, prate pakete, treninge i napredak; treneri i administratori vode termine, klijente, treninge, predloške i biblioteku vježbi. Ista je funkcionalnost kao u iOS aplikaciji (`apex-performance-ios`), s istim pozivima API-ja.

**Dijelovi sustava**

| Repozitorij | Uloga | Kako Android s njim razgovara |
| --- | --- | --- |
| `apex-performance` | ASP.NET Core API (FastEndpoints, EF Core, Hangfire) | REST/JSON preko HTTPS-a, JWT u zaglavlju `Authorization: Bearer`; SignalR hub `hubs/chat` preko WebSocketa; push preko Firebase Cloud Messaginga (backend šalje) |
| `apex-performance-web` | Angular web aplikacija | Nema izravne veze; isti API. `AppEnvironment.webUrl` (isti host bez `/api`) koristi se za poveznice na web (npr. pravila suradnje) |
| `apex-performance-ios` | SwiftUI aplikacija | Nema veze u radu; prijevodi Androida generiraju se iz iOS `Localizable.xcstrings` (`scripts/generate_strings.py`) |

**Tehnologije** (iz `gradle/libs.versions.toml` i `app/build.gradle.kts`)

| Područje | Verzija / biblioteka |
| --- | --- |
| Jezik i build | Kotlin 2.2.0, Android Gradle Plugin 8.11.1, JDK 17 |
| SDK | `minSdk` 26 (Android 8.0), `targetSdk`/`compileSdk` 36 |
| UI | Jetpack Compose (BOM 2025.06.01), Material 3, Material Icons Extended 1.7.8 |
| Mreža | OkHttp 4.12.0 (REST i WebSocket), kotlinx.serialization 1.9.0, kotlinx.coroutines 1.10.2 |
| Slike | Coil 3.2.0 (uključujući GIF) |
| Zdravlje | Health Connect (`androidx.health.connect` 1.1.0) |
| Firebase | BOM 33.16.0: Cloud Messaging, Crashlytics (samo ako postoji `google-services.json`) |
| Ažuriranja | Google Play In-App Updates 2.1.0 |
| Testovi | JUnit 4.13.2; instrumentirani testovi s Compose UI Test |

**Identitet aplikacije:** paket `software.rdd.apexperformance`, verzija iz `app/build.gradle.kts` (`versionName`, `versionCode`).

**Struktura repozitorija**

```
app/src/main/java/software/rdd/apexperformance/
  ApexApp.kt, MainActivity.kt   ulazne točke
  core/auth/       JWT, spremanje tokena (Android Keystore), AuthManager
  core/network/    ApiClient, greške, push, chat hub, offline red treninga, podsjetnik za kraj treninga
  core/health/     Health Connect (puls, dnevni pregled, aktivnosti s drugih uređaja)
  core/navigation/ vlastita navigacija (Screen, Navigator)
  core/util/       jezik, izgled, toastovi, formati datuma, uloge i dozvole, usmjeravanje obavijesti
  core/widget/     widget na početnom zaslonu
  model/           modeli API-ja i poslovna pravila (treninzi, rekordi, chat…)
  ui/              zasloni po značajkama (appointments, clients, trainings, workouts, chat, home, profile…)
app/src/debug/     DemoAPI (izmišljeni podaci za snimke zaslona) – samo debug build
app/src/release/   BuildTypeNetwork bez demo podataka
app/src/test/      JVM unit testovi; app/src/testDebug/ test DemoAPI-ja
app/src/androidTest/ snimke zaslona za Google Play i UI testovi na emulatoru
play-store/        opisi, grafike, politika privatnosti i snimke zaslona za Google Play
scripts/           generiranje prijevoda iz iOS-a, snimanje zaslona na emulatoru
.github/workflows/ CI (Build), objava, snimke zaslona, stanje na Google Playu
```

## 2. Arhitektura

### 2.1 Ulazne točke

| Klasa | Što radi |
| --- | --- |
| `ApexApp` (`Application`) | Inicijalizira `AppearanceSettings`, `AuthManager` i `OfflineTrainingQueue`, stvara kanal obavijesti `apex_default`, primjenjuje odabrani jezik (`AppLanguage.wrap`). |
| `MainActivity` | Jedina aktivnost (`singleTask`). Pri prvom pokretanju traži dozvolu za obavijesti (Android 13+), prima dodir na obavijest (extra `type`, `conversationId`, `trainingId`, `appointmentId`) i prosljeđuje ga `NotificationRouter`u. U `onResume` provjerava sesiju, broj obavijesti, nova pravila suradnje, ažuriranje na Google Playu, šalje offline spremljene treninge i aktivnosti iz Health Connecta. |
| `HealthPermissionsActivity` | Objašnjenje korištenja zdravstvenih podataka i politika privatnosti; otvara je Health Connect. |
| `ApexMessagingService` | FCM: novi token, prikaz obavijesti dok je aplikacija u prvom planu, podsjetnik za kraj treninga. |
| `EndTrainingReceiver` | Gumb **Završi trening** na podsjetniku. |
| `ApexWidgetProvider` | Widget na početnom zaslonu. |

### 2.2 UI i navigacija

- `AppRoot` prikazuje `LoginScreen` ili `HomeView` ovisno o `AuthManager.isAuthenticated`, a iznad njih toast, animirani splash i dijalog za novu verziju.
- Navigacija je vlastita (`core/navigation/Navigator.kt`): svaki tab ima svoj `Navigator` sa stogom `Screen` objekata (kao `NavigationStack` po tabu na iOS-u). `Screen` drži svoje stanje dok je na stogu, a posao pokrenut iz njega (`Screen.launch`) prekida se kad se zaslon zatvori.
- Zaslon s nespremljenim promjenama (`hasUnsavedChanges`) na povratak pita **Odbaciti promjene?**; odabir drugog taba ne briše takav obrazac.
- `HomeState` (u `HomeViewModel`, preživi rotaciju) određuje tabove prema ulozi i dozvolama (vidi 2.4). Chat se otvara preko tabova iz gumba u gornjoj traci, ne kao tab.
- Stanje ekrana drži se u Compose `mutableStateOf`; globalni objekti (`AuthManager`, `ChatStore`, `OfflineTrainingQueue`, `ToastManager`, `NotificationRouter`…) su singletoni.

### 2.3 Komunikacija s API-jem

- `ApiClient` (OkHttp + kotlinx.serialization): `get`, `request`, `send`, `requestData`. Adresa je `AppEnvironment.apiUrl(path)` = `BuildConfig.API_URL` + `/` + putanja.
- Svaki zahtjev nosi `Accept: application/json` i, ako postoji, `Authorization: Bearer <JWT>`.
- JSON: `ignoreUnknownKeys`, `explicitNulls = false`, `coerceInputValues`, `encodeDefaults`. Datumi se čitaju s pomakom, s razlomcima sekundi ili bez pomaka (tada UTC) – `InstantSerializer`. Prevedeni nazivi (`LocalizedText`) dolaze kao `{"translations": {...}}` ili kao JSON string unutar treninga.
- Odgovor 401: sesija se prekida (`AuthManager.expireSession()`) i korisnik se vraća na prijavu s porukom. Ostale greške postaju `ApiException.Validation` (tijelo `ApiErrorResponse` sa šiframa grešaka) ili `ApiException.Server`.
- `mapError` (`NetworkErrorHandler.kt`) pretvara greške u tekst: mrežne greške u poruke o vezi, a šifre API-ja (npr. `1102`) u prijevod iz resursa `err_1102` (`resourceName` + `localizedKey`); 429 bez tijela odgovora prikazuje se kao `1500` (previše pokušaja). Isti mehanizam prevodi vrste termina i zahtjeva koje šalje API. Tekstove dobiva preko `StringProvider` (zadano `AppStrings`), pa se testira bez Android okruženja.
- Prijava koristi `loginErrorMessage`: pogrešna lozinka (`1102`), nepostojeće korisničko ime (`1202`) i 401 prikazuju se isto, „Pogrešno korisničko ime ili lozinka” (ne kao greška mreže ni istek sesije).
- Brojevi (`core/util/AppNumber.kt`, `formatNumber`, `formatDistance`, `formatSpeed`) pišu se s decimalnim zarezom ili točkom prema jeziku aplikacije (`AppLanguage.wrap` postavlja zadani `Locale`): „5,25 km” na hrvatskom, talijanskom i njemačkom, „5.25 km” na engleskom.
- Debug build dodaje `DemoAPI.DemoInterceptor` (`app/src/debug`), koji odgovara izmišljenim podacima samo kad ga uključi test snimki zaslona; release build ga nema.

**Glavni endpointi koje aplikacija koristi** (relativno na `/api`):

| Područje | Endpointi |
| --- | --- |
| Prijava i račun | `authentication/login`, `authentication/forgot-password`, `authentication/change-username`, `users/reset-password`, `profile`, `profile/picture` |
| Termini | `appointments`, `appointments/my-requests`, `appointments/{approve\|decline}/{id}`, `appointments/cancel/{id}`, `appointment-types`, `time-slots/available`, `recurring-appointments/generate-next-week` |
| Zahtjevi | `appointment-requests`, `appointment-requests/pending`, `appointment-requests/{akcija}/{id}`, `appointment-requests/join/{appointmentId}` |
| Klijenti i treneri | `clients`, `clients/{id}`, `clients/current-client`, `coaches/all`, `coaches/current-coach`, `client-goals/{clientId}`, `client-goals/my`, `monthly-reviews` |
| Mjerenja i FMS | `body-measurements`, `functional-movement-screens` |
| Treninzi | `trainings`, `trainings/{id}`, `.../times`, `.../completion`, `.../heart-rate`, `.../session`, `training-templates` (+ `/{id}/assign`), `personal-records`, `external-activities` |
| Vježbe | `workouts`, `workouts/{id}`, `workouts/{id}/favorite`, `workouts/import`, `workouts/guess-muscles`, `workouts/suggested`, `workout-types` |
| Chat | `chat/conversations` (+ `/start`, `/{id}/messages`, `/images`, `/read`, `/block`, `/report`, `/attachments/{id}`), `chat/contacts`, `chat/unread-count`; hub `hubs/chat` |
| Obavijesti i ostalo | `notifications` (+ `/unread-count`, `/read-all`, `/{id}/read`, `/read`), `fcm-tokens`, `rules`, `rules/accept`, `translations` |

### 2.4 Prijava, uloge i dozvole

- Prijava: `POST authentication/login` vraća JWT. Odgovor (`LoginResponse`) ima i `profile` i `profiles`: trener dobiva ["Coach","Client"] pa `LoginScreen` (`ProfileChoiceDialog`) pita „Kako se želiš prijaviti?”. Kao trener zadržava prvi token, Kao klijent šalje prijavu ponovno s `profile: "Client"` (token s ulogom Client i trenerovim vlastitim klijentskim profilom; nova prijava završava prvu sesiju), Natrag ništa ne sprema. Bez `profiles` (klijent, stariji API, demo) prijava ide odmah. `TokenStorage` ga sprema šifriranog (AES/GCM, ključ u Android Keystoreu, alias `software.rdd.jwt`) u `SharedPreferences` `auth`; ako se ključ izgubi (npr. vraćanje podataka na drugi uređaj), token se briše i traži se nova prijava.
- `JwtDecoder` čita `name`, `sub`, `role` i `permissions` (string ili niz) te `exp`. Token se provjerava pri pokretanju i pri svakom povratku aplikacije u prvi plan.
- Uloge u kodu (`core/util/Constants.kt`, `Roles`): `Client`, `Coach` i `Administrator` (iste kao `UserRoles` na API-ju). Osoblje su samo trener i administrator (`Roles.isStaff`, `AuthManager.isStaff`); nova, nepoznata uloga ne dobiva ekrane osoblja dok se ne doda. Samo za administratora: odabir trenera pri kreiranju klijenta (`Roles.canSelectCoachesOfNewClient`). API i dalje sam provjerava ovlasti.
- Dozvole iz tokena: `CanGetClients`, `CanGetAppointments`, `CanCreateAppointment`, `CanGetAppointmentRequests`.

| Tab / funkcija | Klijent | Trener | Administrator |
| --- | --- | --- | --- |
| **Početna** | da | – | – |
| **Termini** / **Zahtjevi** | **Termini** uz `CanGetAppointments`, inače **Zahtjevi** | **Termini** uz `CanGetAppointments`, inače **Zahtjevi** uz `CanGetAppointmentRequests` | kao trener |
| **Treninzi** | odrađeni i aktivnosti | svi treninzi, predlošci, rekordi | kao trener |
| **Vježbe**, **Klijenti** | – (biblioteka vježbi s početne prema planu) | da | da |
| **Profil** | da | da | da |
| Poruke (chat) | da | da | ne |
| Zvono obavijesti | da | uz tab **Termini** | uz tab **Termini** |
| Odobravanje termina i zahtjeva | ne (`Roles.canApproveAppointments`) | da | da |
| Generiranje termina za sljedeći tjedan | ne | da | ne |
| Odabir trenera pri kreiranju klijenta | – | ne (klijent ide njemu) | da |

Ovlasti na podacima u konačnici provjerava API; aplikacija samo skriva ono što uloga ne smije.

### 2.5 Jezik i izgled

- `AppLanguage`: Sustav, hrvatski, engleski, talijanski, njemački. Odabir se sprema u `SharedPreferences` `settings` (`appLanguage`) i na Androidu 13+ usklađuje s jezikom aplikacije u postavkama sustava (zadnja promjena vrijedi). Nakon promjene ponovno se registrira FCM token kako bi push stizao na novom jeziku.
- `AppearanceSettings`: Sustav / Svijetli / Tamni (`appAppearance`).
- Prijevodi su u `res/values*/strings.xml` (engleski zadani, `hr`, `it`, `de`), s istim ključevima kao iOS katalog. `scripts/generate_strings.py <Localizable.xcstrings> app/src/main/res [--check]` ažurira tekstove ključeva koje imaju obje aplikacije (i plurale), čuva komentare i stringove samo za Android, a iOS ključ dodaje samo ako ga Android kod koristi (traži `R.string.…` i `@string/…` u `app/src`) ili je šifra greške API-ja. `--check` samo ispisuje razlike. Tekstovi koji se namjerno razlikuju od iOS-a (Health Connect umjesto Apple Healtha i sl.) popisani su u `scripts/android_string_overrides.json`; skripta ih ne mijenja i upozori kad se iOS tekst promijeni. `res/raw/keep.xml` čuva sve stringove pri smanjivanju resursa jer se šifre API-ja traže po imenu u vremenu izvođenja.

## 3. Podatkovni model

Aplikacija nema lokalnu bazu; podaci dolaze s API-ja. Modeli su u `model/` i odgovaraju DTO-ima backenda.

| Model | Sadržaj i pravila |
| --- | --- |
| `Appointment`, `TimeSlot`, `AppointmentStatus` | Termin s vremenom, klijentima i trenerima. `isActive` = odobren i u budućnosti; `isCompleted` = odobren i prošao. Statusi: `Approved`, `Pending`, `Cancelled` (`BusinessStatus`). |
| `AppointmentRequest`, `SentAppointmentRequest`, `MyAppointmentRequest` | Zahtjevi (otkazivanje, pridruživanje, novi termin). Termin koji je klijent sam zatražio prikazuje se kao zahtjev tipa `NewAppointment`; status `InProgress` prikazuje se kao odobren. |
| `Client`, `ClientPlan`, `Coach`, `UserProfile`, `Profile` | Klijent s kreditima (`isOutOfCredits` kad je manje od 1) i planom (`PrivateCoaching`, `OnlineCoaching`, `Membership`). `Profile.profileType` je `Client`, `Coach`, `Administrator` ili prazan. |
| `ClientGoal`, `MonthlyReview` | Cilj i plan klijenta (cilj, blok, fokus, sljedeća procjena) i mjesečni osvrt trenera. |
| `BodyMeasurement`, `FunctionalMovementScreen` | Tjelesne mjere (visina, težina, opsezi) i FMS procjena (slobodan tekst po testu). |
| `Workout`, `WorkoutType`, `LocalizedText` | Vježba s nazivom i opisom po jezicima, mišićima, kategorijom (`MobilityFlexibility` / `StrengthConditioning`), vrstom tempa (`PerKm`, `Per500m`, `Kmh`) i favoritom po korisniku. `WorkoutLibraryAccess` određuje što klijent vidi u biblioteci prema planu. |
| `Training`, `SaveTrainingRequest`, `TrainingSession` | Trening klijenta s vježbama i serijama (ponavljanja, težina, drop set, trajanje, udaljenost), super serijama, vremenima početka/kraja i pulsom. `sessionId` povezuje treninge više klijenata u istom terminu. `signature` (`createdBy`, `startedBy`, `endedBy`, `completedBy`; `SignaturePerson` s `name` i `role`: `Coach`, `Client`, `Administrator` ili `Staff`, a `name` je null za osoblje prikazano klijentu) dolazi u popisima treninga; `savedByStaff` je istina kad ga je napravio administrator ili osoblje studija. |
| `TrainingTemplate` | Predložak treninga; dodjeljuje se klijentima (`assign`). |
| `PersonalRecord`, `ExerciseRecords` | Rekordi koje računa API (`MaxWeight`, `EstimatedOneRepMax`, `LongestDuration`, `LongestDistance`, `FastestPace`), grupirani po vježbi. |
| `ExternalActivity` | Aktivnost iz Health Connecta (vrsta, vrijeme, udaljenost, energija, puls). |
| `ChatConversation`, `ChatMessage`, `ChatAttachment` | Razgovor trener–klijent, poruke (tekst, slika/GIF, podijeljena vježba), blokiranje i isključivanje. |

Lokalno se čuvaju samo: šifrirani JWT, postavke (jezik, izgled), red offline spremanja treninga (datoteka u `filesDir`), zadnji FCM token, sažetak za widget i token promjena Health Connecta.

## 4. Moduli

| Modul (`ui/…`) | Glavni zasloni | Tko koristi |
| --- | --- | --- |
| `login` | `LoginScreen` (s izborom profila trenera), `ForgotPasswordSheet` | svi |
| `home` | `ClientHomeScreen` (pozdrav, sljedeći trening, paket, cilj i plan, prečaci, Health Connect kartica), `MyPackageScreen`, `NotificationsScreen`, `CooperationRules` | klijent; obavijesti i osoblje |
| `appointments` | `AppointmentsScreen` (kalendar, današnji pregled za osoblje, zahtjevi na čekanju), `CreateAppointmentScreen`, `AppointmentDetailsScreen`, `AppointmentRequestsScreen`, `AppointmentRequestDetailsScreen`, `TodayOverview` | svi, s razlikama po ulozi |
| `clients` | `ClientsScreen`, `ClientDetailsScreen`, `CreateClientScreen`, `ClientGoalScreens` | osoblje |
| `bodymeasurements` | `ClientProgressScreen`, `CreateBodyMeasurementScreen`, `BodyMeasurementDetailsScreen`, grafovi | klijent (pregled), osoblje (unos) |
| `fms` | `FunctionalMovementScreenScreen` | osoblje |
| `trainings` | `StaffTrainingsScreen`, `CompletedTrainingsScreen`, `TrainingFormScreen`, `TrainingSessionScreen`, `TrainingDetailScreen`, `TrainingTemplatesScreen`, `PersonalRecordsScreen`, `TrainingProgress`, `ExternalActivityViews`, `TrainingsCalendar` (mjesečni kalendar i uvoz treninga trenera u klijentskom profilu: `POST trainings/import`, `GET trainings/import/template`; zastavica `isCoachInClientProfile` iz `GET profile`) | osoblje (uređivanje), klijent (pregled) |
| `workouts` | `WorkoutsScreen`, `WorkoutDetailScreen`, `WorkoutEditScreen`, `MuscleMap` | osoblje; klijent čita prema planu |
| `chat` | `ChatListScreen`, `ChatConversationScreen`, `ChatMedia` | klijent i trener |
| `profile` | `UserProfileScreen`, `EditProfileScreen`, `ChangeCredentialsScreens`, jezik i izgled | svi |
| `components`, `theme` | zajedničke komponente, boje, tipografija | – |

**Važnija pravila u kodu**

- Klijent rezervira termin od sutra, osoblje od danas; klijent može zatražiti pridruživanje zauzetom terminu.
- Offline spremanje treninga (`OfflineTrainingQueue`, `OfflineTrainingSync`): bez veze se spremanje čuva u datoteci i šalje kad se veza vrati; nakon što trening nastane na serveru ažurira se, nikad se ne stvara ponovno. Greške se dijele na `OFFLINE`, `REJECTED` (4xx, čeka odluku trenera) i `RETRY_LATER`.
- Zajednički termin (`TrainingSession`): više klijenata trenira u isto vrijeme, svaki ima svoj trening; spremaju se zajedno. Kartica drugog klijenta dobije kopije vježbi (i naziv) unesenih ostalima (`TrainingSession.takingExercisesToCopy`), a Spremi pokaže prvi nedovršeni trening i što mu nedostaje (`firstIncomplete`). Novi treninzi se sami spremaju i pokreću kad aplikacija ode u pozadinu (`autosave` na `ON_STOP`), osim za klijenta dodanog u već spremljenu sesiju otvorenu za uređivanje: taj se sprema samo gumbom Spremi i ne dobiva kopije vježbi ostalih. Natrag s novim treninzima spremljenima u pozadini pita „Zadrži / Obriši treninge” (`Screen.handlesBack`).
- Rekordi i ponavljanje zadnjeg treninga računaju se u `TrainingHistory`; napredak (volumen, ponavljanja, mišićne skupine) u `TrainingProgress`.

## 5. Obavijesti, pozadinski poslovi i integracije

### Push obavijesti (Firebase Cloud Messaging)

- Radi samo ako je app izgrađena s `app/google-services.json` (nije u gitu). Token se šalje na `POST fcm-tokens` s platformom `android`, verzijom, modelom uređaja, jezikom aplikacije i prethodnim tokenom; pri odjavi token se briše.
- Dodir obavijesti otvara zaslon prema polju `type` (`NotificationRouter`):

| `type` | Otvara |
| --- | --- |
| `appointment_request` | Zahtjevi (ili Termini → zahtjevi) |
| `appointment_updated` | Termini |
| `appointment_reminder` | Termini i taj termin (`appointmentId`) |
| `body_measurement` | Napredak klijenta (Početna) / Klijenti za osoblje |
| `client_goal`, `monthly_review` | Početna |
| `monthly_review_reminder` | Klijenti |
| `package_reminder` | Početna → Moj paket |
| `training` | Treninzi i taj trening (`trainingId`) |
| `training_end_reminder` | Isto; poruka samo s podacima, s gumbom **Završi trening** |
| `chat_message` | Poruke i taj razgovor (`conversationId`) |

- Podsjetnik za kraj treninga (`TrainingEndReminder`): gumb poziva `PUT trainings/{id}/times` s `onlyIfRunning`, za trening i ostale treninge iste sesije; ako ne uspije, obavijest se vraća.

### Ostalo

| Što | Gdje | Opis |
| --- | --- | --- |
| Chat u stvarnom vremenu | `ChatHub`, `ChatStore` | WebSocket na `hubs/chat?access_token=…` (SignalR JSON protokol, bez SignalR biblioteke); događaji `MessageReceived`, `MessagesRead`, `ConversationUpdated`; WebSocket ping svakih 15 s (server prekida vezu nakon 30 s tišine). |
| Health Connect | `core/health` | Samo čitanje, samo dok je aplikacija otvorena. Puls tijekom treninga (min/max/prosjek šalje se na API), dnevni pregled (san, koraci, aktivna energija, puls u mirovanju – samo na uređaju, ne šalje se), aktivnosti drugih aplikacija iz zadnjih 30 dana (šalju se na `external-activities`). |
| Widget | `core/widget` | Klijent: sljedeći termin i paket; osoblje: sljedeći današnji termin i zahtjevi na čekanju; odjavljen: „Prijavi se u Apex”. Podatke upisuje aplikacija kad učita početnu ili termine. |
| Ažuriranje aplikacije | `AppUpdateChecker` | Google Play In-App Updates, jednom po pokretanju (samo za instalacije s Google Playa). |
| Crashlytics | `build.gradle.kts`, manifest | Izvještaji o rušenju samo iz release buildova. |
| Pravila suradnje | `CooperationRulesGate` | Klijent na individualnim treninzima mora prihvatiti aktualnu verziju pravila (`rules`, `rules/accept`) prije korištenja aplikacije. |
| Potrošen paket | `ClientLockGate` (`ui/home/ClientLock.kt`) | `isLocked` iz `clients/current-client` (pravilo je u API-ju): klijent ima samo tabove Početna (`ClientLockedScreen`, poruka i gumb na profil) i Profil, bez chata i zvonca. Provjera pri ulasku i u `onResume`; bez polja (stariji API) aplikacija ostaje otvorena. |

## 6. Konfiguracija

Samo nazivi i namjena; vrijednosti tajni nisu u repozitoriju.

| Naziv | Gdje | Namjena |
| --- | --- | --- |
| `BuildConfig.API_URL` | `app/build.gradle.kts` | Debug: testni API (može se zamijeniti s `-PapiUrl=…`); release: produkcijski API. |
| `apiUrl` (Gradle svojstvo) | naredbeni redak | Lokalni API za debug build. |
| `google-services.json` | `app/` (nije u gitu) | Firebase projekt; bez njega nema pusha ni Crashlyticsa. |
| `keystore.properties` + upload keystore | korijen (nije u gitu) | Potpisivanje release bundlea (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). |
| `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | GitHub secrets | Potpisivanje u workflowu objave. |
| `GCP_WORKLOAD_IDENTITY_PROVIDER`, `GCP_PLAY_SERVICE_ACCOUNT` | GitHub variables | Pristup Google Play API-ju bez spremljenog ključa (Workload Identity Federation). |
| `crashlyticsEnabled` | manifest placeholder | `false` u debugu, `true` u releaseu. |

## 7. Build, CI i objava

| Naredba | Rezultat |
| --- | --- |
| `./gradlew assembleDebug` | debug APK (testni API, DemoAPI uključiv) |
| `./gradlew testDebugUnitTest` | JVM unit testovi |
| `./gradlew assembleRelease` / `bundleRelease` | minificirani release APK / potpisani AAB |

| Workflow | Okidač | Što radi |
| --- | --- | --- |
| `build.yml` (**Build**) | svaki push, ručno | `assembleDebug testDebugUnitTest`, zatim `assembleRelease` |
| `google-play.yml` (**Publish to Google Play**) | ručno | potpisani AAB s bilješkama iz `release-notes.txt` na interno i/ili zatvoreno testiranje (`tracks`, `status`, `upload`) |
| `play-screenshots.yml` (**Google Play screenshots**) | ručno ili push na `feature/play-screenshots` | prvo `DemoAPITest`, zatim snimke zaslona na emulatoru s demo podacima, na granu `play-screenshots` |
| `manual-screenshots.yml` (**User manual screenshots**) | ručno ili push na `docs/manual-screenshots` | slike zaslona za korisnički priručnik (`ManualScreenshots`, hrvatski, demo podaci, bez statusne trake, 540 px) kao artefakt; ručno se kopiraju u `docs/images/prirucnik` |
| `store-status.yml` (**Store status**) | svaki dan 04:20 UTC, ručno | stanje na Google Playu u `store-status.json` na grani `store-status` (za dashboard) |

Grana `production` je glavna. Svaka objava traži novi `versionCode` (i `versionName`) u `app/build.gradle.kts` te tekst u `release-notes.txt` (hrvatski, najviše 500 znakova). Detalji jednokratnog postavljanja Google Playa su u `README.md`.

## 8. Testovi

| Vrsta | Mjesto | Pokretanje |
| --- | --- | --- |
| JVM unit testovi (JUnit 4) | `app/src/test/java/software/rdd/apexperformance/` | `./gradlew testDebugUnitTest` (CI **Build** na svaki push) |
| Test demo podataka (samo debug) | `app/src/testDebug/…/DemoAPITest.kt` | dio `testDebugUnitTest` |
| Instrumentirani (emulator) | `app/src/androidTest/…` (`PlayStoreScreenshots`, `ManualScreenshots`, `LanguageSwitchTest`, `WebPlayerFullscreenTest`) | `./gradlew connectedDebugAndroidTest` ili workflow snimki zaslona |

**Pokrivenost unit testova**

| Test | Što provjerava |
| --- | --- |
| `JwtDecoderTest` | čitanje JWT-a, greške formata, istek |
| `AppLanguageTest` | jezik iz oznake i usklađivanje s postavkama sustava |
| `NotificationRouterTest` | koji tab i koji zapis otvara svaka vrsta push obavijesti |
| `OfflineTrainingSyncTest` | klasifikacija grešaka, red čekanja, trening se ne stvara dvaput |
| `TrainingEndReminderTest` | čitanje podsjetnika za kraj treninga |
| `TrainingSessionTest`, `TrainingFormDraftsTest`, `TrainingHistoryTest`, `TrainingRulesTest` | zajednički termin, poništavanje u obrascu, rekordi i ponavljanje, brojevi serija, oznake super serija, tijelo spremanja i predloška |
| `PackageSummaryTest` | izračun paketa, odobravanje samo za osoblje (trener, administrator) |
| `HealthMathTest`, `ExternalActivityTest`, `DistanceFormatTest` | san, puls, aktivnosti s drugih uređaja, formati udaljenosti i tempa |
| `ModelRulesTest` | biblioteka vježbi po planu, kategorije i pretraga vježbi, krediti, profil, aktivni/odrađeni termini, zahtjevi, chat |
| `SerializersTest` | datumi API-ja, `LocalizedText` u svim oblicima, greške API-ja |
| `LoginProfileTest` | profil prijave: `profile` se šalje samo kad je izabran, izbor samo kad API vrati više profila |
| `FormatsAndEnvironmentTest` | formati brojeva (decimalni separator po jeziku) i datuma, imena resursa za šifre API-ja, adresa API-ja |
| `LocalizedLogicTest` | `LocalizedText.localized` i `ExerciseRecords.group` po jeziku, `mapError` i poruke prijave (`1102`, `1202`, 401, 429), uloge (`Roles`) |
| `StringResourcesTest` | sva četiri jezika imaju iste ključeve i iste parametre (`%s`, `%1$d`…), nema praznih tekstova, plurali imaju `other`, ključevi su u obliku koji traži `resourceName` |
| `UserPictureTest`, `DemoAPITest` | poveznica slike; svaki demo odgovor se dekodira u modele |

Unit testovi ne zovu pravi API ni vanjske servise; koriste izmišljene podatke.

### GET ne mijenja podatke

Radnje koje mijenjaju podatke (odobri/odbij/otkaži termin, odobri/odbij zahtjev, pridruživanje,
generiranje rasporeda za idući tjedan) šalju se `HttpMethod.POST` (prazno tijelo, `Content-Length: 0`).
API još neko vrijeme prima i GET za starije verzije aplikacije. `ApiRequestConventionsTest` provjerava
da nijedan takav poziv u kodu ne ide GET-om, a `DemoAPITest.actionsThatChangeDataArePosts` da ih demo
API prima POST-om.

## 9. Poznata ograničenja i nalazi

| # | Što | Gdje | Zašto je važno | Prijedlog | Status |
| --- | --- | --- | --- | --- | --- |
| 1 | Nema prijevoda za šifru greške `1500` (previše zahtjeva). | `res/values*/strings.xml`; backend `RateLimiting.cs` vraća 429 s `generalErrors: ["1500"]` za prijavu, zaboravljenu lozinku i chat poruke. | Korisnik vidi samo „1500” umjesto poruke. | Dodati `err_1500` u sva četiri jezika (i u iOS katalog, iz kojeg se generira). | Ispravljeno (2026-12-09) |
| 2 | Hrvatski tekstovi miješaju „ti” i „Vi”. | `values-hr/strings.xml`, npr. `already_in_appointment`, `err_1100`, `error_unauthorized`, `error_network`, `my_requests_subtitle`, `no_templates`, `select_*`, `you_will_be_signed_out`, `update_available_message_play`, `logout_question`. | Nedosljedan ton; dogovoren je neformalni „ti”. | Prepraviti u „ti” (u iOS katalogu pa ponovno generirati). | Ispravljeno (2026-12-09) |
| 3 | Pravopisne greške u hrvatskom. | `values-hr/strings.xml`: `change_password` „Promjeni lozinku”, `change_username` „Promjeni korisničko ime” (→ Promijeni), `approve_request_question` „odoriti” (→ odobriti), `password_changed_successfully` / `username_changed_successfully` „izmjenjen/a” (→ izmijenjen/a), `generate_recurring_appointments` „slijedeći” (→ sljedeći). | Vidljivo korisnicima. | Ispraviti u izvoru prijevoda. | Ispravljeno (2026-12-09) |
| 4 | `README.md` je zastario. | `README.md` | Navodi samo engleski, hrvatski i talijanski (postoji i njemački) i samo tri vrste push obavijesti. | Ažurirati README ili uputiti na ovaj dokument. | Ispravljeno (2026-12-10): jezici, sve vrste push obavijesti i upute za prijevode |
| 5 | Administrator nema svoju konstantu uloge. | `core/util/Constants.kt` | Sve što nije `Client` smatra se osobljem, pa bi nova uloga (npr. samo za čitanje) dobila prava osoblja u sučelju. API i dalje provjerava ovlasti. | Dodati `ADMINISTRATOR` i eksplicitne provjere ako se uvedu nove uloge. | Ispravljeno (2026-12-10): `Roles.ADMINISTRATOR`, `isStaff`, `isAdministrator`; nepoznata uloga nije osoblje |
| 6 | Dio logike nije testabilan na JVM-u. | `LocalizedText.localized`, `ExerciseRecords.group`, `mapError` | Koriste `ApexApp.appContext`, pa ih unit testovi ne mogu pozvati bez Android okruženja. | Jezik/`Context` prosljeđivati kao parametar. | Ispravljeno (2026-12-10): `StringProvider` / jezik kao parametar, `LocalizedLogicTest` |
| 7 | Komentar u kodu navodi tri jezika pusha. | `PushTokenService.FcmTokenRequest.language` | Šalje se i `de`; komentar je zastario. | Ažurirati komentar. | Ispravljeno (2026-12-10) |
| 8 | `scripts/generate_strings.py` je brisao plurale i stringove samo za Android (s komentarima) i dodavao ~28 neiskorištenih iOS ključeva. | `scripts/generate_strings.py` | Ponovno generiranje bi pokvarilo build i tekstove. | Način spajanja i `--check`. | Ispravljeno (2026-12-10): mijenja samo tekstove zajedničkih ključeva, čuva sve ostalo, `android_string_overrides.json` za namjerne razlike |
| 9 | Pogrešna prijava (401) prikazivala se kao „Sesija je istekla”, nepostojeći korisnik kao „Korisnik nije pronađen”, a 429 bez tijela kao greška poslužitelja. | `LoginScreen`, `mapError` | Zbunjujuće poruke pri prijavi. | Kao na iOS-u. | Ispravljeno (2026-12-10): `loginErrorMessage` |
| 10 | Udaljenost i tempo uvijek s hrvatskim zarezom, a težine na grafu uvijek s točkom, bez obzira na jezik aplikacije. | `model/Training.kt`, `formatNumber` | Na engleskom „5,25 km”, na hrvatskom „80.4 kg”. | Decimalni separator po jeziku. | Ispravljeno (2026-12-10): `AppNumber` |
| 11 | „Sredstva” / „Credits / Crediti / Guthaben” za preostale termine; „Leđa” za ključ `back` (na Androidu se ne prikazuje, gumb koristi `back_button`). | `values*/strings.xml` (`back`, `credits`, `credits_remaining`, `out_of_credits`, `remaining_includes_reserved`, `unknown_coach`) | Pogrešan ili nejasan tekst. | Isti tekstovi kao na iOS-u. | Ispravljeno (2026-12-10) |

### Sesija iz današnjeg termina

`AppointmentDetailsScreen` treneru (uloga `Coach`) za današnji odobreni termin s klijentima prikazuje redak
**Trening s klijentima termina**: učita `Training.loadAll()` (za „prošli put”; bez njih se sesija ipak otvara) i otvara
`TrainingSessionScreen(clients, history)` sa svim klijentima termina. Sesija počinje gumbom Započni kao svaka nova.
### Pristupačnost (TalkBack)

- Ikona s radnjom mora imati `contentDescription`; ukrasna ikona uz tekst ima `null`.
- Kvačica „odabrano” u izbornicima i popisima ima opis `R.string.a11y_selected` („Odabrano”), pa TalkBack čita
  odabranu stavku.
- Strelice kalendara (`CalendarMonth`) imaju oznake „Prethodni mjesec” / „Sljedeći mjesec”, a slika u chatu opis
  „Slika” i radnju „Otvori sliku”.
- Veličine teksta su u `sp`, pa prate veličinu fonta sustava.
