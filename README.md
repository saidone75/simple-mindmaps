# 🧠✨ Alice's Simple Mind Maps

Un'applicazione per creare mappe mentali e trasformarle in giochi divertenti.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![Java CI](https://github.com/saidone75/simple-mindmaps/actions/workflows/build.yml/badge.svg)](https://github.com/saidone75/simple-mindmaps/actions/workflows/build.yml)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_alice-s-simple-mind-maps&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_alice-s-simple-mind-maps)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_alice-s-simple-mind-maps&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_alice-s-simple-mind-maps)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_alice-s-simple-mind-maps&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_alice-s-simple-mind-maps)

**Versione 0.4.0** · [Changelog](CHANGELOG.md)

## Funzionalità

- Mappe create da zero, da template o generate con AI.
- Editor SVG con trascinamento dei nodi, riordino compatto senza sovrapposizioni, zoom, pan, griglia e salvataggio automatico.
- Personalizzazione di testi, descrizioni, emoji, immagini, colori e collegamenti.
- Immagini caricate da file, tramite URL o cercate su Wikimedia durante la generazione AI.
- Esportazione in PNG e PDF, con formati A4 e A3 per il PDF; importazione ed esportazione delle mappe in ZIP.
- Accesso con account e mappe private per ciascun proprietario; cambio password dalla pagina *Preferenze*.
- Pubblicazione di giochi delle immagini tramite link pubblico revocabile.
- Interfacce adattate a computer, tablet e dispositivi mobili.

## Requisiti

- **JDK 25**.
- **Linux x86_64** per il runtime nativo PyTorch incluso nel POM; altre piattaforme richiedono dipendenze native compatibili.
- **Maven 3.7.0 o successivo**; consigliato Maven 3.9+.
- Un browser moderno.
- Connessione a Internet al primo avvio per scaricare il modello di embedding e le librerie native richieste da DJL/PyTorch. La generazione AI e la ricerca Wikimedia richiedono inoltre accesso ai rispettivi servizi.

Lo stack comprende **Spring Boot 4.2.0**, Spring Security, Spring Data JPA, Thymeleaf, SQLite e JavaScript senza framework frontend.

## Avvio locale

Clona il repository e crea la directory dei dati:

```bash
git clone https://github.com/saidone75/simple-mindmaps.git
cd simple-mindmaps
mkdir -p data
```

Configura l'account iniziale e avvia l'applicazione con il profilo `dev`:

```bash
export INITIAL_USER_LOGIN=alice
read -rsp 'Password iniziale: ' INITIAL_USER_PASSWORD; echo
export INITIAL_USER_PASSWORD
export SPRING_PROFILES_ACTIVE=dev
mvn spring-boot:run
```

Apri **http://localhost:9080/maps** ed effettua l'accesso. L'utente iniziale viene creato solo se entrambe le variabili sono valorizzate e l'account non esiste già. Cambiare le variabili non modifica la password di un account esistente.

In alternativa, dopo avere configurato le credenziali, `bash run.sh` avvia il profilo `dev` con il debugger Java sulla porta `9000`.

### Configurazione

| Variabile                | Uso                                          | Valore predefinito            |
|--------------------------|----------------------------------------------|-------------------------------|
| `INITIAL_USER_LOGIN`     | Nome dell'utente da creare al primo avvio    | Vuoto                         |
| `INITIAL_USER_PASSWORD`  | Password dell'utente iniziale                | Vuoto                         |
| `OPENAI_API_KEY`         | Chiave per la generazione delle mappe con AI | Vuoto                         |
| `OPENAI_MODEL`           | Modello usato per la generazione             | `gpt-6-luna`                  |
| `SPRING_PROFILES_ACTIVE` | Profilo di esecuzione                        | Nessun profilo esplicito      |
| `SERVER_PORT`            | Porta HTTP                                   | `9080`                        |
| `WIKIMEDIA_USER_AGENT`   | Identificazione delle richieste a Wikimedia  | Definita in `application.yml` |

Per usare le funzioni AI, imposta `OPENAI_API_KEY` prima dell’avvio.

```bash
read -rsp 'Chiave API OpenAI: ' OPENAI_API_KEY; echo
export OPENAI_API_KEY
```

Il [prompt di sistema](src/main/resources/prompts/mindmap-system.md) viene letto in UTF-8 all’avvio. Per usare un file esterno, imposta `APP_OPENAI_SYSTEM_PROMPT=file:/percorso/mindmap-system.md`. Mantieni `%d` per la profondità massima e `%s` per la regola delle etichette dei rami. Scrivi le percentuali letterali come `%%`.

### Build e avvio del JAR

Per compilare e verificare il progetto con i test già presenti:

```bash
mvn -B clean verify
```

L'artefatto eseguibile è `target/mindmaps-0.4.0.jar`. Con credenziali e directory dei dati già configurate:

```bash
java -jar target/mindmaps-0.4.0.jar --spring.profiles.active=prod
```

Il profilo `dev` scrive i log in console e su file, mentre `prod` li scrive in `./log/mindmaps.log`. I profili sono di Spring: non occorre un profilo Maven `-Pprod`.

Per costruire il JAR saltando l'esecuzione dei test è disponibile `bash build.sh`.

## Gioco delle immagini

### Pubblicare una mappa

1. Nell'editor, aggiungi almeno un'immagine ai nodi.
2. Apri la card *Da mappa a gioco*, chiusa per impostazione predefinita, e premi *Pubblica come gioco*.
3. Copia il link pubblico e condividilo con i bambini: non occorre un account per giocare.

La pubblicazione crea una copia della mappa. Le modifiche nell’editor diventano pubbliche quando premi *Aggiorna gioco pubblicato*.

*Aggiorna gioco pubblicato* crea una nuova copia e un nuovo link, disattivando quello precedente. *Ritira pubblicazione* disabilita il link e impedisce ulteriori tentativi nelle partite già avviate.

Ogni insegnante ha una **pagina pubblica dei giochi** con un indirizzo stabile, per esempio `/play/teachers/alice`. Puoi aprirla dall’elenco delle mappe o dall’editor per vedere tutti i giochi pubblicati.

### Giocare

Premi *Giochiamo!* e trascina ogni immagine nella sua casella, oppure selezionala e tocca la destinazione. Dopo un errore compare uno degli indizi associati all’immagine trascinata, scelto a caso, oppure un incoraggiamento se non ce ne sono. Puoi scrivere fino a tre indizi per nodo nell’editor; nelle nuove mappe AI vengono generati automaticamente.

Su dispositivi touch puoi avvicinare o allontanare due dita per regolare lo zoom, sia nell’editor sia nel gioco. Usa *−* per rimpicciolire e *+* per ingrandire la mappa; trascina lo sfondo con la manina per spostarti. *Vedi tutta la mappa* la adatta alla finestra.

Ogni immagine sistemata fa avanzare verso uno dei cinque titoli premio, personalizzabili dall’insegnante. Errori e tempo non penalizzano il bambino. Alla fine puoi premere *Giochiamo ancora ↻* oppure *Scegli un altro gioco* per tornare alla pagina dell’insegnante. Il pulsante *Suoni attivi* permette di attivare o disattivare l’audio.

## Persistenza ed esportazione

SQLite usa il file **`./data/mindmaps.db`**. Conserva e includi nei backup le directory `data` e `upload`, che contengono il database e le immagini. Configura il percorso delle immagini con `app.upload.directory` o `APP_UPLOAD_DIRECTORY`.

Il backup automatico del database gira alle **02:00** nel fuso orario del server e conserva le ultime **30 copie** in `./backup`. Configuralo con le proprietà `app.db-backup.*` o le variabili `DB_BACKUP_ENABLED`, `DB_BACKUP_CRON`, `DB_BACKUP_DIRECTORY` e `DB_BACKUP_RETENTION_COUNT`. Imposta la conservazione a 0 per mantenere tutte le copie o `DB_BACKUP_ENABLED=false` per disattivare il job.

Per eseguire il backup alle **03:30**, imposta la seguente espressione cron a sei campi prima dell’avvio.

```bash
export DB_BACKUP_CRON="0 30 3 * * *"
```

La pulizia delle immagini orfane gira alle **03:00** e conserva per almeno sette giorni i file senza riferimenti. Mappe, immagini alternative e giochi pubblicati contano come riferimenti. Configurazione tramite `app.image-cleanup.enabled`, `app.image-cleanup.cron` e `app.image-cleanup.retention-days`.

Da *Preferenze*, amministratori e co-amministratori possono creare, elencare, bloccare e cancellare utenti, reimpostare password, nominare co-amministratori e gestire l’abilitazione AI.

Le password degli utenti sono memorizzate come hash BCrypt. Le mappe private sono accessibili solo al proprietario; i link pubblici consentono di giocare senza accedere all'editor.

Usa *Esporta* nell’editor per scaricare la mappa e le immagini locali in un file ZIP. Da *Modelli pronti → Importa mappa* puoi caricare ZIP o precedenti JSON e creare una nuova mappa privata.

Per PNG e PDF, il server converte l’SVG dell’editor. Accetta SVG fino a **25 MB** e immagini finali fino a **40 milioni di pixel**, con un massimo di **16384 pixel per lato**. Il server blocca script e definizioni XML esterne e scarica le immagini remote solo da indirizzi pubblici.

## Lingue dell’interfaccia

L’applicazione supporta **italiano, inglese e arabo**. Usa i collegamenti *Italiano*, *English* e *العربية* in alto alla pagina; la scelta viene conservata nel cookie `mindmaps-language` per un anno e ha precedenza sulle preferenze del browser. Senza cookie viene usata la prima lingua supportata tra quelle preferite dal browser; se nessuna è supportata, viene usato l’italiano. Questa scelta determina anche la lingua delle nuove mappe AI. Puoi cambiare lingua anche aggiungendo `?lang=it`, `?lang=en` o `?lang=ar` all’indirizzo della pagina.

I cataloghi UTF-8 sono `src/main/resources/messages.properties` (italiano e fallback), `messages_en.properties` (inglese) e `messages_ar.properties` (arabo). L’interfaccia araba segue la lettura da destra a sinistra; le coordinate della mappa rimangono invariate. I template usano le espressioni Thymeleaf `#{chiave}`, il backend `Messages.text(...)` e il JavaScript `MindMapI18n.t(...)`. I testi dei nodi e le mappe già salvate restano invariati; la generazione AI di nuove mappe usa la lingua scelta, mentre la trascrizione da foto conserva quella della fotografia. Nell’editor, il cambio lingua attende il salvataggio delle modifiche.

Usa chiavi brevi e semantiche, raggruppate per funzione, come `ui.password.help`, `ui.user.delete.warning` e `backend.map.notFound`; evita chiavi ricavate dalle frasi tradotte.

## Endpoint principali

Le pagine usano Thymeleaf e l’editor comunica con le API interne. Gli endpoint di gestione richiedono l’autenticazione. Form e richieste JavaScript che modificano dati inviano il token CSRF di sessione, anche nei giochi pubblici. Dopo un aggiornamento dell’applicazione, ricarica le pagine già aperte prima di inviare modifiche.

| Metodo | Percorso                       | Funzione                                                                      |
|--------|--------------------------------|-------------------------------------------------------------------------------|
| `GET`  | `/login`                       | Accesso                                                                       |
| `GET`  | `/maps`                        | Elenco delle proprie mappe                                                    |
| `GET`  | `/maps/{id}`                   | Editor                                                                        |
| `GET`  | `/api/maps/{id}`               | Dati della mappa privata                                                      |
| `POST` | `/api/map-generations`         | Avvia una creazione AI in background e restituisce l’identificativo           |
| `GET`  | `/api/map-generations/{id}`    | Restituisce stato, attività corrente e nodi preparati della propria richiesta |
| `POST` | `/maps/{id}/publish`           | Pubblicazione del gioco                                                       |
| `POST` | `/maps/{id}/unpublish`         | Ritiro della pubblicazione                                                    |
| `GET`  | `/api/maps/{id}/export/zip`    | Archivio ZIP con mappa e immagini locali                                      |
| `GET`  | `/api/maps/{id}/export/json`   | Esportazione JSON precedente, mantenuta per compatibilità                     |
| `POST` | `/api/maps/import`             | Importazione di un file ZIP o JSON in una nuova mappa privata                 |
| `POST` | `/api/maps/{id}/export/png`    | Esportazione PNG dall'SVG                                                     |
| `POST` | `/api/maps/{id}/export/pdf`    | Esportazione PDF dall'SVG                                                     |
| `GET`  | `/play/teachers/{teacherName}` | Pagina pubblica dei giochi dell’insegnante                                    |
| `GET`  | `/play/{token}`                | Pagina pubblica del gioco                                                     |
| `POST` | `/play/{token}/start`          | Avvio di una partita pubblica                                                 |
| `POST` | `/play/{token}/attempt`        | Verifica di un abbinamento                                                    |

## Contributi e licenza

Per proporre miglioramenti, apri una issue o una pull request nel repository.

Il progetto è distribuito con licenza **GNU GPL v3 o successiva**.
