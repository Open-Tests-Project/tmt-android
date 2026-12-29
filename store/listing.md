# The app's page on Google Play

The texts and pictures of the store listing, kept here so that they change
with the app. They are typed into the Play Console by hand; nothing here is
sent by itself. Google's limits: a name of 30 characters, a short
description of 80, a full description of 4000, release notes of 500.

The page is the earlier app's, `com.zsimo.trailmakingtest`, which this one
updates since version 2.0.0.

**Privacy policy:** https://open-tests-project.github.io/tmt-android/privacy.html
(`docs/privacy.html`; it works once `docs/` is on `master` and GitHub Pages
is turned on for this repository, branch `master`, folder `/docs`)

## English (en-US)

**Name:** Trail Making Test

**Short description:** Open source. Connect numbers and letters in order. For research; sends nothing.

**Full description:**

A trail-making test for research and teaching. Connect the circles in order, as fast as you can: first numbers (part A), then numbers and letters in turn (part B).

FOR EVERYONE
• A short practice before each part, with a moving example
• The time and the mistakes of each part, their difference and their ratio
• Answer by drawing one line, or by touching each circle
• The full test with 25 circles for a tablet, and a short form with 13 larger circles for a phone. Either can be chosen on any device

FOR RESEARCHERS AND TEACHERS
• Research mode saves every session on the device, with a participant code
• The time of every circle, every mistake, every lift of the finger and the line that was drawn
• Sheets are generated: the same for everyone, or new at every session, with trails of nearly the same length
• The size of the circles in millimetres, as the device reports it, is saved with every session
• Saved sessions are exported as one zip file: tables in CSV and the sessions in JSON. You choose which tests and days to export, and where the file goes

WHAT IT DOES NOT DO
• It sends nothing. The app asks for no permission and cannot use the network.
• It gives no norms, cut-offs or diagnoses. A time on a touch screen cannot be compared with a time on paper, or with a time on another device. This is a research tool, not a diagnostic tool, and it gives no medical advice.

VERSION 2.0
This version was written again from the start. Its sheets are new, so times cannot be compared with those of version 1. A phone now starts with the short form; the test with 25 circles is in the settings. It needs Android 8 or later.

In English and Italian. The app is free and open source (MIT licence), part of the Open Tests Project: github.com/Open-Tests-Project/tmt-android

**Release notes, 2.0.1:**

The test is now called "Trail Making Test" everywhere in the app.
On a dark screen the green is stronger and the large buttons are easier to read.
The test itself has not changed, and your saved sessions stay on the device.

For studies: you can label the time point of the sessions ("before", "after"), and every session names the app's measurement version.

## Italiano (it-IT)

**Nome:** Trail Making Test

**Descrizione breve:** Open source. Collega numeri e lettere in ordine. Per ricerca; non invia nulla.

**Descrizione completa:**

Un test di trail making per la ricerca e la didattica. Collega i cerchi in ordine, il più velocemente possibile: prima i numeri (parte A), poi numeri e lettere alternati (parte B).

PER TUTTI
• Una breve prova prima di ogni parte, con un esempio animato
• Il tempo e gli errori di ogni parte, la loro differenza e il loro rapporto
• Si risponde tracciando una sola linea o toccando ogni cerchio
• Il test completo con 25 cerchi per i tablet e una forma breve con 13 cerchi più grandi per i telefoni. Si possono scegliere entrambi su qualsiasi dispositivo

PER CHI FA RICERCA E PER CHI INSEGNA
• La modalità ricerca salva ogni sessione sul dispositivo, con un codice del partecipante
• Il tempo di ogni cerchio, ogni errore, ogni volta che il dito si solleva e la linea tracciata
• I fogli sono generati: uguali per tutti o nuovi a ogni sessione, con percorsi di lunghezza quasi uguale
• La dimensione dei cerchi in millimetri, come la indica il dispositivo, è salvata con ogni sessione
• Le sessioni salvate si esportano in un unico file zip: tabelle in CSV e sessioni in JSON. Si sceglie quali test e giorni esportare, e dove mandare il file

CHE COSA NON FA
• Non invia nulla. L'app non chiede permessi e non può usare la rete.
• Non dà norme, soglie o diagnosi. Un tempo su touchscreen non è confrontabile con un tempo su carta, né con un tempo su un altro dispositivo. È uno strumento di ricerca, non uno strumento diagnostico, e non dà indicazioni mediche.

VERSIONE 2.0
Questa versione è stata riscritta da capo. I fogli sono nuovi: i tempi non sono confrontabili con quelli della versione 1. Un telefono ora parte dalla forma breve; il test con 25 cerchi è nelle impostazioni. Richiede Android 8 o successivo.

In italiano e in inglese. L'app è gratuita e open source (licenza MIT) e fa parte dell'Open Tests Project: github.com/Open-Tests-Project/tmt-android

**Note di rilascio, 2.0.1:**

Il test ora si chiama "Trail Making Test" ovunque nell'app.
Su uno schermo scuro il verde è più deciso e i pulsanti grandi si leggono meglio.
Il test in sé non è cambiato, e le sessioni salvate restano sul dispositivo.

Per gli studi: puoi indicare il momento della rilevazione delle sessioni ("prima", "dopo"), e ogni sessione riporta la versione di misura dell'app.

## Pictures

- `icon-512.png`: the project's picture of the icon,
  `design/icons/trail-making.png` of `open-tests-spec`, at 512 by 512.
- `feature-graphic-1024x500.png`: the wide picture at the top of the page,
  the icon with its bands carried on to both sides.
- `screenshots/en-US/` and `screenshots/it-IT/`: seven phone pictures each,
  1080 by 1920, in the order they are shown: part A, part B, instructions,
  the result, the first screen, a saved session, the export page. The
  participants "P01" to "P03" are sessions played by a script on an
  emulator, not people.
