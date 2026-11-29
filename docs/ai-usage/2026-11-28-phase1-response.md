Υλοποίησα τη Φάση 1 τοπικά στο `feature/central-controller-optimization`. **Η επαλήθευση μέσω Maven παραμένει εκκρεμής**, επειδή το `mvn` δεν είναι διαθέσιμο στο Windows PATH.

Δημιούργησα:

- [CentralConfig.java](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/src/main/java/gr/aueb/dmst/elevators/central/CentralConfig.java>): αμετάβλητες ρυθμίσεις, CLI επιλογές, έλεγχοι ορίων, θυρών, endpoints, διπλοτύπων και timeouts.
- [ElevatorClient.java](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/src/main/java/gr/aueb/dmst/elevators/central/ElevatorClient.java>): απομόνωση HTTP επικοινωνίας, επαναχρησιμοποίηση `HttpClient`, έλεγχοι αποκρίσεων και διατήρηση interruption.
- Στον [φάκελο tests](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/src/test/java/gr/aueb/dmst/elevators/central>): `CentralConfigTest.java`, `ElevatorClientTest.java`, `CentralControllerTest.java`, `DispatchCompatibilityTest.java` και το βοήθημα `StubElevator.java`.
- [Αναφορά αλλαγών](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/docs/central-controller-phase1.md>) και [τεκμηρίωση ΠΤΝ](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/docs/ai-usage/2026-11-28-central-optimization.md>), με χωριστά αρχεία ιστορικού, αρχικού σχεδίου και τελικής απάντησης.

Τροποποίησα:

- [CentralController.java](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/src/main/java/gr/aueb/dmst/elevators/central/CentralController.java>): χρησιμοποιεί τις νέες κλάσεις και αναφέρει σαφώς αποτυχία εκκίνησης, άκυρη θύρα ή δεύτερη εκκίνηση.
- [DispatchAlgorithm.java](<C:/Users/user/OneDrive - aueb.gr/Επιφάνεια εργασίας/ProgII-SmartElevator/smart-elevators-NEXUS/src/main/java/gr/aueb/dmst/elevators/central/DispatchAlgorithm.java>): κοινή λογική επιλογής, με διατήρηση nearest-available και επιλογής του πρώτου σε ισοπαλία.

Η αντιστοίχιση με την εκφώνηση καταγράφεται αναλυτικά στην αναφορά:

| Αλλαγή | Απαίτηση ή κριτήριο |
|---|---|
| CLI και επικύρωση ρυθμίσεων | Παραμετροποίηση λειτουργίας και όρια 2–20 / 3–200, σ. 5 |
| Διαχωρισμός configuration/HTTP και refactoring | Ποιότητα κώδικα και σχεδιασμός, σ. 7–8 |
| Έλεγχοι επικοινωνίας και startup | Λειτουργικότητα και ποιότητα κώδικα, σ. 8 |
| Νέα JUnit tests | Έλεγχοι και κάλυψη, σ. 8 |
| Αναφορά και ακριβές ιστορικό ΠΤΝ | Τεκμηρίωση και διαφάνεια χρήσης ΠΤΝ, σ. 6–7 |

Οι συγκεκριμένες νέες κλάσεις αποτελούν επιλογές υλοποίησης, όχι πρόσθετες απαιτήσεις του καθηγητή. Διατηρήθηκαν οι υπάρχουσες REST διεπαφές, οι constructors, οι προεπιλογές, το `start(0)` και η σειριακή εξυπηρέτηση.

Πραγματικά αποτελέσματα επαλήθευσης:

- **Επιτυχής μεταγλώττιση όλου του production κώδικα** με JDK 27 και `javac --release 17`.
- **42 επιτυχημένα assertions** σε προσωρινό standalone smoke harness, με τοπικούς HTTP servers και διαδρομή με τους υπάρχοντες Elevator Controllers.
- **JUnit/Maven: δεν εκτελέστηκαν.** Τα νέα JUnit tests δεν έχουν ακόμη μεταγλωττιστεί με τις πραγματικές JUnit dependencies. Οι απόπειρες `mvn clean test` και `mvn clean package` απέτυχαν στην εύρεση του εργαλείου. Τα παλαιότερα 14 επιτυχημένα tests παραμένουν ιστορική καταγραφή.

Από τη ρίζα του repository στο WSL εκτέλεσε, κατά προτίμηση με Java 17:

```sh
mvn clean test
mvn clean package
```

Παραμένουν ανοικτά η επιβεβαίωση των κοινών REST προδιαγραφών, η επικοινωνία με οθόνες και η ενσωμάτωση του Evaluation System. Για το τελευταίο χρειάζονται συμφωνημένο πρωτόκολλο, σενάρια, μετρικές, αποτελέσματα και δοκιμές μεταξύ υποσυστημάτων. Ο υπάρχων regex parser εξακολουθεί να μην αποτελεί πλήρη JSON validator· δεν έγινε benchmark απόδοσης.

Δεν τροποποιήθηκαν τα υποσυστήματα των συνεργατών, το `pom.xml` ή υπάρχοντα tests. Δεν έγινε commit, push ή merge.
