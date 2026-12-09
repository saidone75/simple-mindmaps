# 🧠✨ Alice's Simple Mind Maps

Un'applicazione per creare mappe mentali e trasformarle in giochi divertenti.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![Java CI](https://github.com/saidone75/simple-mindmaps/actions/workflows/build.yml/badge.svg)](https://github.com/saidone75/simple-mindmaps/actions/workflows/build.yml)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_alice-s-simple-mind-maps&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_alice-s-simple-mind-maps)
[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_alice-s-simple-mind-maps&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_alice-s-simple-mind-maps)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=saidone75_alice-s-simple-mind-maps&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=saidone75_alice-s-simple-mind-maps)

Versione in sviluppo: **0.3.4-SNAPSHOT**. Le novità sono raccolte nel [changelog](CHANGELOG.md).

## Funzionalità

- Mappe create da zero, da template o generate con AI.
- Editor SVG con trascinamento dei nodi, riordino compatto senza sovrapposizioni, zoom, pan, griglia e salvataggio automatico. *Adatta alla griglia* allinea posizioni e dimensioni dei nodi, rispettando lo spazio necessario al contenuto. Le modifiche si possono annullare e ripristinare.
- Personalizzazione di testi, descrizioni, emoji, immagini, colori e collegamenti. Le immagini si possono ingrandire e spostare nel riquadro.
- Immagini caricate da file, tramite URL o cercate su Wikimedia durante la generazione AI.
- Nell’editor immagini, *Cerca* apre un campo con il testo del nodo modificabile prima della conferma, poi avvia la ricerca semantica su Wikimedia usando le parole scelte e il titolo della mappa come contesto: applica il primo risultato e mostra fino a nove alternative.
- Nelle nuove mappe AI vengono salvate fino a nove immagini Wikimedia candidate per nodo. Clicca sull’immagine nell’editor per vedere le anteprime e scegliere un’alternativa.
- Lo switch *Salva immagini*, nella toolbar dell’editor, è attivo per impostazione predefinita: conserva le immagini esterne nella cartella del server `./upload` e salva nel database il riferimento al file.
- Duplicazione ed eliminazione delle mappe. Le card di *Le mie mappe* si possono riordinare trascinando la maniglia ⠿, anche su dispositivi touch, oppure usando le frecce quando la maniglia ha il focus.
- Esportazione in PNG e PDF, con formati A4 e A3 per il PDF; importazione ed esportazione delle mappe in ZIP, con importazione compatibile con i precedenti JSON.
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

I virtual thread sono abilitati in `application.yml` tramite `spring.threads.virtual.enabled`. Anche la generazione delle mappe li utilizza, mantenendo il limite di due attività contemporanee e otto in coda.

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

La chiave OpenAI serve alla generazione AI; la creazione manuale delle mappe non la richiede.

Il prompt di sistema è in `src/main/resources/prompts/mindmap-system.md`. Per usare un file esterno al JAR, imposta `APP_OPENAI_SYSTEM_PROMPT=file:/percorso/mindmap-system.md`. Il file viene letto in UTF-8 all’avvio: `%d` indica la profondità massima e `%s` la regola delle etichette dei collegamenti; eventuali percentuali letterali vanno scritte come `%%`. Riavvia l’applicazione dopo averlo modificato.

Per abilitare la generazione AI, imposta `OPENAI_API_KEY` nell’ambiente prima dell’avvio:

```bash
read -rsp 'Chiave API OpenAI: ' OPENAI_API_KEY; echo
export OPENAI_API_KEY
```

### Build e avvio del JAR

Per compilare e verificare il progetto con i test già presenti:

```bash
mvn -B clean verify
```

L'artefatto eseguibile è `target/mindmaps-0.3.4-SNAPSHOT.jar`. Con credenziali e directory dei dati già configurate:

```bash
java -jar target/mindmaps-0.3.4-SNAPSHOT.jar --spring.profiles.active=prod
```

Il profilo `dev` scrive i log in console e su file, mentre `prod` li scrive in `./log/mindmaps.log`. I profili sono di Spring: non occorre un profilo Maven `-Pprod`.

Per costruire il JAR saltando l'esecuzione dei test è disponibile `bash build.sh`.

## Gioco delle immagini

### Pubblicare una mappa

1. Nell'editor, aggiungi almeno un'immagine ai nodi.
2. Apri la card *Da mappa a gioco*, chiusa per impostazione predefinita, e premi *Pubblica come gioco*.
3. Copia il link pubblico e condividilo con i bambini: non occorre un account per giocare.

La pubblicazione salva una copia della mappa con gli stessi testi, collegamenti, colori, disposizione e dimensioni dei nodi. Le modifiche successive nell'editor non cambiano il gioco già pubblicato.

*Aggiorna gioco pubblicato* crea una nuova copia e un nuovo link, disattivando quello precedente. *Ritira pubblicazione* disabilita il link e impedisce ulteriori tentativi nelle partite già avviate.

Ogni insegnante ha anche una **pagina pubblica dei giochi**, con il nome utente nell’indirizzo (per esempio `/play/teachers/alice`), raggiungibile dall’elenco delle mappe e dall’editor. Il suo indirizzo resta lo stesso quando aggiungi, aggiorni o ritiri un gioco. Mostra un pulsante grande per ogni mappa pubblicata, con l’immagine del nodo principale o un’icona di riserva: basta sceglierne uno per iniziare. Il link mostrato dopo la pubblicazione continua ad aprire il singolo gioco.

### Giocare

Premi *Giochiamo!* e trascina ogni immagine nella sua casella, oppure selezionala e tocca la destinazione. Dopo un errore compare uno degli indizi associati all’immagine trascinata, scelto a caso, oppure un incoraggiamento se non ce ne sono. Puoi scrivere fino a tre indizi per nodo nell’editor; nelle nuove mappe AI vengono generati automaticamente.

Su dispositivi touch puoi avvicinare o allontanare due dita per regolare lo zoom, sia nell’editor sia nel gioco. Usa *−* per rimpicciolire e *+* per ingrandire la mappa; trascina lo sfondo con la manina per spostarti. *Vedi tutta la mappa* la adatta alla finestra.

Ogni immagine sistemata fa avanzare verso uno dei cinque titoli premio, personalizzabili dall’insegnante. Errori e tempo non penalizzano il bambino. Alla fine puoi premere *Giochiamo ancora ↻* oppure *Scegli un altro gioco* per tornare alla pagina dell’insegnante. Il pulsante *Suoni attivi* permette di attivare o disattivare l’audio.

## Persistenza ed esportazione

Il database SQLite è salvato in **`./data/mindmaps.db`**, rispetto alla directory da cui viene avviata l'applicazione. Non è richiesto un server database esterno. Conserva le directory `data` e `upload` tra gli avvii e includile entrambe nei backup: contengono database e immagini salvate. La cartella delle immagini è configurabile con `app.upload.directory` (o `APP_UPLOAD_DIRECTORY`).

Il database viene salvato automaticamente ogni notte alle **02:00**, nel fuso orario del server, in `./backup`. Il job usa `VACUUM INTO`, verifica l’integrità della copia e mantiene gli ultimi **30 backup**. Le copie precedenti vengono eliminate soltanto dopo un backup riuscito. Configurazione tramite `DB_BACKUP_ENABLED`, `DB_BACKUP_CRON`, `DB_BACKUP_DIRECTORY` e `DB_BACKUP_RETENTION_COUNT`; un valore di conservazione inferiore a 1 disattiva la cancellazione delle copie. Il job è attivo per impostazione predefinita e può essere disabilitato con `DB_BACKUP_ENABLED=false`; le proprietà `app.db-backup.*` sono configurabili anche esternamente. Sono definite in `application.yml`.

Per cambiare l’orario, modifica `app.db-backup.cron` oppure imposta `DB_BACKUP_CRON` prima dell’avvio. Ad esempio, per eseguire il backup ogni notte alle **03:30**:

```bash
export DB_BACKUP_CRON="0 30 3 * * *"
```

Il cron usa sei campi (secondi, minuti, ore, giorno del mese, mese, giorno della settimana). La nuova pianificazione viene applicata al riavvio dell’applicazione.

Il job di pulizia delle immagini orfane viene eseguito ogni notte alle 03:00: considera mappe, alternative e copie pubblicate, ed elimina i file solo dopo il commit della rimozione dei metadati. Un’immagine deve risultare orfana da almeno sette giorni prima di essere eliminata. Il job rimuove anche i file senza metadati più vecchi del periodo di conservazione. Configurazione: `app.image-cleanup.enabled`, `app.image-cleanup.cron` e `app.image-cleanup.retention-days`.

Da *Preferenze*, amministratori e co-amministratori possono creare, elencare, bloccare e cancellare utenti, reimpostare password, nominare co-amministratori e gestire l’abilitazione AI.

Le password degli utenti sono memorizzate come hash BCrypt. Le mappe private sono accessibili solo al proprietario; i link pubblici consentono di giocare senza accedere all'editor.

Usa *Esporta* nell’editor per scaricare la mappa e le immagini locali in un file ZIP. Da *Modelli pronti → Importa mappa* puoi caricare ZIP o precedenti JSON e creare una nuova mappa privata.

Per esportare un’immagine della mappa, il browser invia l'SVG corrente al backend, che produce il file PNG o PDF scaricabile. Il PDF supporta A4 e A3.

L’esportazione accetta SVG fino a **25 MB** e immagini finali fino a **40 milioni di pixel**, con massimo **16384 pixel per lato**. Script e definizioni XML esterne sono bloccati; le immagini remote vengono scaricate solo da indirizzi pubblici e normalizzate prima del rendering.

## Lingue dell’interfaccia

L’applicazione supporta **italiano e inglese**. Usa i collegamenti *Italiano* e *English* in alto alla pagina; la scelta viene conservata nel cookie `mindmaps-language` per un anno. L’italiano è la lingua predefinita. Puoi cambiare lingua anche aggiungendo `?lang=it` o `?lang=en` all’indirizzo della pagina.

I cataloghi UTF-8 sono `src/main/resources/messages.properties` (italiano e fallback) e `messages_en.properties` (inglese). I template usano le espressioni Thymeleaf `#{chiave}`, il backend `Messages.text(...)` e il JavaScript `MindMapI18n.t(...)`. I testi dei nodi e le mappe già salvate restano invariati; la generazione AI di nuove mappe usa la lingua scelta, mentre la trascrizione da foto conserva quella della fotografia. Nell’editor, il cambio lingua attende il salvataggio delle modifiche.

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
