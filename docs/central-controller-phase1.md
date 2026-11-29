# Central Controller Optimization - Φάση 1

Ημερομηνία υλοποίησης: 28/11/2026. Ενημέρωση επαλήθευσης: 29/11/2026. Branch: `feature/central-controller-optimization`.
Αρχικό commit: `262bd66` (Merge pull request #6 from PeriklhsOrfanos/docs/update-readme).
Το branch και το καθαρό working tree επιβεβαιώθηκαν πριν από τις αλλαγές.
Δεν πραγματοποιήθηκε commit, push, merge ή αλλαγή branch.

## Πηγή απαιτήσεων και διάκριση από τεχνικές επιλογές

Πρωτεύουσα πηγή: επίσημη εκφώνηση `0-intro.pdf`, έκδοση 7/10/2026,
τοπικό αντίγραφο `C:/Users/user/Downloads/Prog II/0-intro.pdf`.
Οι σελίδες 5-6 ορίζουν ελάχιστες απαιτήσεις και κοινή τυποποίηση.
Οι σελίδες 7-8 ορίζουν τεχνική αναφορά, τεκμηρίωση ΠΤΝ και κριτήρια βαθμολόγησης.
Το εγκεκριμένο σχέδιο Φάσης 1 καθορίζει το εύρος αυτής της υλοποίησης, όχι νέες
υποχρεωτικές απαιτήσεις του καθηγητή.

| Αλλαγή | Πηγή / κριτήριο | Αιτιολόγηση και χαρακτηρισμός |
|---|---|---|
| Διαμόρφωση μέσω CLI | σ. 5: γραμμή εντολών και διαμόρφωση παραμέτρων | Υποχρεωτική δυνατότητα. Τα συγκεκριμένα flags είναι επιλογή υλοποίησης. |
| Όρια 2-20 ανελκυστήρων, 3-200 ορόφων | σ. 5: ρητά όρια | Διατηρούνται και ελέγχονται στα όρια. |
| `CentralConfig` | σ. 8: ποιότητα κώδικα | Προαιρετικός σχεδιασμός: μία αμετάβλητη πηγή ρυθμίσεων και επικύρωσης. |
| Έλεγχος θυρών, endpoints, διπλοτύπων, timeouts | σ. 5: παραμετροποίηση, σ. 8: λειτουργικότητα/ποιότητα | Αποφυγή εσφαλμένης εκκίνησης ή αντιστοίχισης δύο IDs στην ίδια διεύθυνση. Δεν είναι ανεξάρτητες απαιτήσεις της εκφώνησης. |
| `ElevatorClient` και επαναχρησιμοποίηση `HttpClient` | σ. 5: εντολές προς ανελκυστήρες, σ. 8: ποιότητα/έλεγχοι | Απομόνωση HTTP επικοινωνίας για ανεξάρτητους ελέγχους. Δεν προστίθεται dependency. |
| Έλεγχοι HTTP status, ID, ορόφου, κίνησης, interruption | σ. 8: λειτουργικότητα/ποιότητα/έλεγχοι | Αποφυγή ανάθεσης σε μη έγκυρο ή μη διαθέσιμο ανελκυστήρα και ψευδούς επιβεβαίωσης άφιξης. |
| Μικρότερος `CentralController` | σ. 8: σχεδιασμός/ποιότητα κώδικα | Συντονισμός αιτημάτων χωρίς ανάμιξη με κατασκευή HTTP requests και ρυθμίσεων. |
| Σαφή σφάλματα εκκίνησης και καθαρισμός server | σ. 8: λειτουργικότητα/ποιότητα | Διπλή εκκίνηση ή δεσμευμένη θύρα αναφέρονται στον καλούντα αντί να αποτυγχάνουν σιωπηρά. |
| Κοινή επιλογή στο `DispatchAlgorithm` | σ. 8: ποιότητα κώδικα/αλγόριθμοι | Αφαίρεση δεύτερου ίδιου βρόχου, χωρίς αλλαγή nearest-available ή ισοπαλιών. |
| Νέα JUnit tests και HTTP fixture | σ. 8: έλεγχοι και κάλυψη | Έλεγχος πραγματικών failure paths και παλινδρομήσεων, χωρίς αφαίρεση παλαιών tests. |
| Αναφορά και αρχείο χρήσης ΠΤΝ | σ. 7: τεχνική αναφορά/ΠΤΝ, σ. 8: τεκμηρίωση | Καταγραφή αλλαγών, πραγματικών αποτελεσμάτων, προτροπών και απαντήσεων. |

Δεν υποστηρίζεται ότι η απόδοση βελτιώθηκε μετρήσιμα: δεν έγινε benchmark.
Οι νέες κλάσεις είναι απλές κλάσεις Java SE, χωρίς interfaces, frameworks ή υπηρεσίες.

## Αρχική κατάσταση και προβλήματα

Ο Central Controller είχε ενσωματωμένα configuration, HTTP επικοινωνία,
dispatch orchestration και lifecycle. Τα endpoints περιορίζονταν στο localhost,
οι θύρες ανελκυστήρων δίνονταν μόνο από constructor και τα timeouts ήταν σταθερά.
Η CLI επέτρεπε μόνο πλήθος ανελκυστήρων/ορόφων.
Το `start(int)` εκτύπωνε IOException χωρίς να ενημερώνει τον καλούντα με εξαίρεση.
Δεν υπήρχε προστασία από δεύτερη εκκίνηση.
Οι δύο μέθοδοι ανάθεσης περιείχαν επαναλαμβανόμενη επιλογή πλησιέστερου ανελκυστήρα.

Υπήρχαν ήδη σημαντικοί έλεγχοι HTTP status, reported ID/floor και interruption.
Μεταφέρθηκαν, δεν παρουσιάζονται ως εξ ολοκλήρου νέα λειτουργικότητα.

## Αρχεία

Τροποποιήθηκαν:

- `src/main/java/gr/aueb/dmst/elevators/central/CentralController.java`
- `src/main/java/gr/aueb/dmst/elevators/central/DispatchAlgorithm.java`

Δημιουργήθηκαν:

- `src/main/java/gr/aueb/dmst/elevators/central/CentralConfig.java`
- `src/main/java/gr/aueb/dmst/elevators/central/ElevatorClient.java`
- `src/test/java/gr/aueb/dmst/elevators/central/CentralConfigTest.java`
- `src/test/java/gr/aueb/dmst/elevators/central/ElevatorClientTest.java`
- `src/test/java/gr/aueb/dmst/elevators/central/CentralControllerTest.java`
- `src/test/java/gr/aueb/dmst/elevators/central/DispatchCompatibilityTest.java`
- `src/test/java/gr/aueb/dmst/elevators/central/StubElevator.java` (HTTP test fixture)
- `docs/central-controller-phase1.md` (παρούσα αναφορά)
- `docs/ai-usage/2026-11-28-central-optimization.md`
- `docs/ai-usage/2026-11-28-phase1-transcript.md`
- `docs/ai-usage/2026-11-28-phase1-plan.txt` (ακριβές αρχικό συνημμένο)
- `docs/ai-usage/2026-11-28-phase1-response.md` (ακριβής τελική απάντηση)

Τα `ElevatorController.java`, `UserInterface.java`, `pom.xml`, README και όλα τα
υπάρχοντα tests διατηρήθηκαν ανέπαφα.

## Τελικός σχεδιασμός

`CLI -> CentralConfig -> CentralController -> ElevatorClient -> Elevator Controllers`

Ο `CentralController` χρησιμοποιεί επίσης τον `DispatchAlgorithm` για επιλογή.
Το `CentralConfig` κρατά αμετάβλητα αντίγραφα διευθύνσεων, όρια και timeouts.
Το `ElevatorClient` χρησιμοποιεί έναν `HttpClient` ανά instance και επιστρέφει
`OptionalInt.empty()` για μη διαθέσιμη/ακατάλληλη κατάσταση και `false` για
αποτυχία κίνησης. Άκυρα τοπικά IDs/προορισμοί απορρίπτονται πριν από την αποστολή.
Το interruption αποκαθίσταται και ήδη interrupted threads δεν στέλνουν εντολές.

Οι υπάρχοντες constructors του Central Controller διατηρούνται. Προστέθηκε
constructor `CentralController(CentralConfig)`. Διατηρούνται `start()`, `start(int)`,
`getPort()`, `stop()`, καθώς και το `private synchronized handleRequest`.
Η αποτυχία startup πλέον προκαλεί `IllegalStateException` με αιτία, ενώ άκυρη θύρα
προκαλεί `IllegalArgumentException`. Μετά από αποτυχημένο bind επιτρέπεται νέα προσπάθεια.
Το `stop()` παραμένει ασφαλές πριν/μετά από διακοπή και υποστηρίζεται επανεκκίνηση.

## CLI και προεπιλογές

Η παλιά εντολή παραμένει έγκυρη:

```sh
java -cp target/classes gr.aueb.dmst.elevators.central.CentralController 2 10
```

Πλήρες παράδειγμα προαιρετικών ρυθμίσεων:

```sh
java -cp target/classes gr.aueb.dmst.elevators.central.CentralController 2 10 --port=8080 --elevator-endpoints=http://localhost:8081,http://localhost:8082 --connect-timeout-ms=2000 --status-timeout-ms=2000 --movement-timeout-ms=3000
```

| Ρύθμιση | Προεπιλογή |
|---|---|
| Πλήθος ανελκυστήρων / ορόφων | 4 / 10 |
| Θύρα Central | 8080 |
| Endpoints | `http://localhost:8081` και διαδοχικές θύρες |
| Connect / status / movement timeout | 2000 / 2000 / 3000 ms |

Η σειρά endpoints αντιστοιχεί στα γράμματα A, B, ... T και το πλήθος τους πρέπει
να ισούται με το πλήθος ανελκυστήρων. Επιτρέπονται absolute HTTP(S) base URLs με
κενό path ή `/`. Δεν επιτρέπονται credentials, query, fragment ή πρόσθετο path.
Η θύρα 0 επιτρέπεται στον Central server για δυναμική ανάθεση, όχι σε προορισμό HTTP.
Τα timeouts πρέπει να είναι θετικά. Άγνωστες/διπλές επιλογές και επιπλέον positional
arguments απορρίπτονται με σαφές μήνυμα.
Ο έλεγχος διπλοτύπων κανονικοποιεί πεζά/κεφαλαία host/scheme, τελικό slash και
default θύρες 80/443. Δεν εκτελεί DNS για να εντοπίσει διαφορετικά aliases του ίδιου host.

## Συμβατότητα REST

Διατηρούνται οι μέθοδοι, διαδρομές και μορφές των μηνυμάτων:

- Central: `GET /api/health`, `POST /api/requests`.
- Elevator: `GET /api/elevator/status`, `POST /api/elevator/move`.
- Movement body: ακέραιος προορισμός με `Content-Type: text/plain`.
- Passenger request: `originFloor`, `destinationFloor`.
- Επιτυχία: `assignedElevator`, `originFloor`, `destinationFloor`, `result: ARRIVED`.
- Σφάλματα: 400, 405, 502 (pickup/destination failure), 503 (no available elevators).
- Σειριακή ανανέωση θέσεων, pickup και κατόπιν destination, χωρίς νέο endpoint ή concurrency.

Οι ακέραιοι των elevator responses ελέγχονται ώστε π.χ. `7.5` να μην διαβάζεται
λανθασμένα ως `7`. Η αναγνώριση πεδίων παραμένει regex, όχι πλήρης JSON parser:
δεν πιστοποιείται πλήρης συντακτική εγκυρότητα αυθαίρετων JSON ή διπλών κλειδιών.
Ο parser επιβατικών αιτημάτων διατηρήθηκε για να μη διευρυνθεί η αλλαγή συμπεριφοράς.

Η διατήρηση της τοπικής API δεν ισοδυναμεί με συμμόρφωση προς την κοινή προδιαγραφή.
Δεν εντοπίστηκε επίσημο κοινό REST specification στο repository.

## Έλεγχοι και πραγματικά αποτελέσματα

| Έλεγχος | Πριν | Μετά |
|---|---|---|
| Maven/JUnit | README: ιστορική καταγραφή 14 επιτυχιών, 0 failures/errors, 4 integration στις 27/11/2026· δεν επανεκτελέστηκε baseline πριν τις αλλαγές | WSL, 29/11/2026: 73 tests, 0 failures, 0 errors, 0 skipped, Java 17.0.21.1 |
| `mvn clean test` | Το Maven δεν ήταν διαθέσιμο στο Windows PATH του agent | Ο χρήστης εκτέλεσε στο WSL: BUILD SUCCESS, 16.622 s, ολοκλήρωση 16:14:23 +02:00 |
| `mvn clean package` | Δεν εκτελέστηκε από τον agent | Ο χρήστης εκτέλεσε στο WSL: BUILD SUCCESS, 01:22 min, ολοκλήρωση 16:16:02 +02:00, δημιουργήθηκε JAR |
| Μεταγλώττιση όλων των production `.java` | Δεν εκτελέστηκε | Επιτυχία με JDK 27 `javac --release 17` |
| Προσωρινό standalone smoke harness | Δεν υπήρχε | 42 assertions επιτυχή, exit code 0, με τοπικούς HTTP servers |

Η επαλήθευση Maven πραγματοποιήθηκε από τον χρήστη μέσω WSL στις 29/11/2026.
Ο agent επιβεβαίωσε τα αποτελέσματα διαβάζοντας και τα επτά τοπικά
`target/surefire-reports/TEST-*.xml`, καθώς και την ύπαρξη του
`target/smart-elevators-nexus-1.0-SNAPSHOT.jar` (24183 bytes).
Οι χρόνοι/ενδείξεις BUILD SUCCESS τεκμηριώνονται από τα screenshots που παρέδωσε
ο χρήστης. Η Java 17.0.21.1 επιβεβαιώθηκε από το property `java.version` των reports.
Δεν παρουσιάζεται η εκτέλεση WSL ως εκτέλεση του agent.

| Test suite | Tests | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| CentralConfigTest | 33 | 0 | 0 | 0 |
| CentralControllerTest | 5 | 0 | 0 | 0 |
| DispatchAlgorithmTest | 6 | 0 | 0 | 0 |
| DispatchCompatibilityTest | 2 | 0 | 0 | 0 |
| ElevatorClientTest | 19 | 0 | 0 | 0 |
| ElevatorControllerTest | 4 | 0 | 0 | 0 |
| NexusIntegrationTest | 4 | 0 | 0 | 0 |
| **Σύνολο** | **73** | **0** | **0** | **0** |

Διατηρήθηκαν οι 14 αρχικές περιπτώσεις ελέγχου και προστέθηκαν 59 νέες,
συμπεριλαμβανομένων των επιμέρους εκτελέσεων των parameterized tests.

Το smoke harness έλεγξε όρια/ρυθμίσεις, απόρριψη διπλοτύπων, ισοπαλίες και συμφωνία
overloads του dispatch, έγκυρες και άκυρες αποκρίσεις, interruption, lifecycle/bind
failure, υπάρχοντα HTTP μηνύματα και τις απαντήσεις 200/502/503.
Επιπλέον εκτέλεσε αίτημα με τους αμετάβλητους πραγματικούς Elevator Controllers
(A στον 1, B στον 6, αίτημα 7 -> 3: επιλέχθηκε B).
Αυτά ΔΕΝ αποτελούν αποτέλεσμα εκτέλεσης JUnit. Το harness ήταν προσωρινό βοήθημα
στο workspace του εργαλείου, όχι πρόσθετο production subsystem.
Η πρώτη HTTP δοκιμή εμποδίστηκε από το sandbox (loopback permission denied)·
η επανάληψη εκτός sandbox ολοκληρώθηκε επιτυχώς.
Ο έλεγχος διαθεσιμότητας Maven μέσω WSL δεν επέστρεψε εγκαίρως και διακόπηκε.
Δεν αναφέρονται φανταστικοί αριθμοί επιτυχημένων JUnit tests ή κάλυψης.

Τα νέα JUnit tests καλύπτουν όρια διαμόρφωσης, endpoints/duplicates, timeouts,
immutable storage, μη διαθέσιμους/busy ανελκυστήρες, κακοσχηματισμένα πεδία,
IDs, λανθασμένο reported destination, HTTP failures, interruption, startup,
restart και υφιστάμενα REST status/body/content-type και σειρά κινήσεων.
Τα configured request timeouts ελέγχονται με καθυστερημένο τοπικό server και latch.
Δεν έγινε ανεξάρτητη μέτρηση connect timeout σε πραγματικό δίκτυο.

Οι ακόλουθες εντολές ολοκληρώθηκαν από τον χρήστη στο WSL· για επανάληψη από τη ρίζα του repository:

```sh
cd '/mnt/c/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS'
git branch --show-current
mvn clean test
mvn clean package
```

Η μεταγλώττιση και εκτέλεση των παλαιών και νέων JUnit tests με τις πραγματικές
JUnit dependencies επιβεβαιώθηκε στο WSL με Java 17.0.21.1. Η εκκρεμότητα Maven
της αρχικής αναφοράς έκλεισε στις 29/11/2026. Το προηγούμενο ακριβές ιστορικό
και η τελική απάντηση της 28/11 διατηρούνται αμετάβλητα ως ιστορικά τεκμήρια.

## Εκκρεμείς απαιτήσεις και Evaluation System

- Επιβεβαίωση επίσημων κοινών REST συμβολαίων και κατόπιν δοκιμές μεταξύ ομάδων.
- REST επικοινωνία με οθόνες: δεν εντοπίστηκε αντίστοιχη υλοποίηση. Η κονσόλα UI
  δεν αρκεί ως απόδειξη κάλυψης αυτής της απαίτησης.
- Evaluation System: δεν έχει υλοποιηθεί. Χρειάζονται CLI/configuration,
  κοινό πρωτόκολλο, σενάρια κίνησης, συμφωνημένες μετρικές και εμφάνιση αποτελεσμάτων
  (σ. 6), επικοινωνία προς Central και από ανελκυστήρες και έλεγχοι ενσωμάτωσης.
- Οι αλλαγές στα υποσυστήματα συνεργατών θα απαιτήσουν συντονισμό. Ο υφιστάμενος
  Elevator Controller δεν εκθέτει επόμενες στάσεις ή διασυνδέσεις κινητήρα/θυρών/οθονών.
- Η μετακίνηση παραμένει στιγμιαία, χωρίς αλλαγή του passenger lifecycle ή ουράς στάσεων.
- Παραμένουν η πραγματική αξιολόγηση απόδοσης/διαλειτουργικότητας, η πλήρης τεχνική
  αναφορά και το προωθητικό βίντεο που προβλέπει η συνολική εργασία.

Δεν προστέθηκαν placeholder endpoints, adapters ή εικασίες για το Evaluation System.
Η παρούσα φάση δεν δηλώνει ολοκλήρωση της συνολικής εργασίας.
