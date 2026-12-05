# Contrat SQLite de Fixora

Ce contrat relie les activités Android d’Adam à la couche SQLite d’Omar. Les interfaces Java définissent les signatures utilisées par les écrans. Le schéma et les signatures ci-dessous sont intégrés et validés par les tests instrumentés de la branche `android-sqlite-ui`. [AuthData.java](../app/src/main/java/com/adamOmar/fixora/repositories/AuthData.java) · [ReportData.java](../app/src/main/java/com/adamOmar/fixora/repositories/ReportData.java)

```text
Activités Java et layouts XML → AuthRepository et ReportRepository → DatabaseHelper → fixora.db
```

## Base v1

Utiliser le fichier `fixora.db`, version 1, avec `SQLiteOpenHelper`. Activer les clés étrangères dans `onConfigure` avec `db.setForeignKeyConstraintsEnabled(true)`. Dans les modèles Java, les identifiants restent des `String` et `createdAt` reste un `Date`. Stocker `createdAt` en millisecondes Unix et faire la conversion dans le repository. Générer un UUID texte pour chaque nouvel utilisateur, signalement et commentaire.

```sql
CREATE TABLE users (
    id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0),
    fullName TEXT NOT NULL CHECK (length(trim(fullName)) > 0),
    email TEXT NOT NULL COLLATE NOCASE UNIQUE
        CHECK (length(email) > length('@fsm.u-monastir.tn') AND email LIKE '%@fsm.u-monastir.tn'),
    passwordHash TEXT NOT NULL CHECK (length(passwordHash) > 0),
    passwordSalt TEXT NOT NULL CHECK (length(passwordSalt) > 0),
    role TEXT NOT NULL CHECK (role IN ('student', 'teacher', 'admin', 'technician')),
    institutionalId TEXT CHECK (
        institutionalId IS NULL OR (
            length(institutionalId) = 8 AND institutionalId NOT GLOB '*[^0-9]*'
        )
    ),
    verified INTEGER NOT NULL DEFAULT 0 CHECK (verified IN (0, 1)),
    CHECK (role NOT IN ('student', 'teacher') OR institutionalId IS NOT NULL)
);

CREATE TABLE reports (
    id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0),
    title TEXT NOT NULL CHECK (length(trim(title)) > 0),
    description TEXT NOT NULL CHECK (length(trim(description)) > 0),
    location TEXT NOT NULL CHECK (length(trim(location)) > 0),
    observedAt TEXT NOT NULL CHECK (length(trim(observedAt)) > 0),
    photoUrl TEXT NOT NULL DEFAULT '',
    authorId TEXT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    authorName TEXT NOT NULL,
    authorRole TEXT NOT NULL CHECK (authorRole IN ('student', 'teacher')),
    status TEXT NOT NULL CHECK (status IN (
        'PENDING_VALIDATION', 'SUBMITTED_TO_ADMIN', 'IN_PROGRESS',
        'TO_CONFIRM', 'RESOLVED', 'REJECTED'
    )),
    technicianId TEXT REFERENCES users(id) ON DELETE RESTRICT,
    positiveVotes INTEGER NOT NULL DEFAULT 0 CHECK (positiveVotes >= 0),
    negativeVotes INTEGER NOT NULL DEFAULT 0 CHECK (negativeVotes >= 0),
    createdAt INTEGER NOT NULL CHECK (createdAt > 0),
    CHECK (
        (status IN ('IN_PROGRESS', 'TO_CONFIRM', 'RESOLVED') AND technicianId IS NOT NULL)
        OR
        (status IN ('PENDING_VALIDATION', 'SUBMITTED_TO_ADMIN', 'REJECTED') AND technicianId IS NULL)
    )
);

CREATE TABLE comments (
    id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0),
    reportId TEXT NOT NULL REFERENCES reports(id) ON DELETE CASCADE,
    authorId TEXT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    authorName TEXT NOT NULL,
    text TEXT NOT NULL CHECK (length(trim(text)) > 0),
    createdAt INTEGER NOT NULL CHECK (createdAt > 0)
);

CREATE TABLE votes (
    reportId TEXT NOT NULL REFERENCES reports(id) ON DELETE CASCADE,
    voterId TEXT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    voterRole TEXT NOT NULL CHECK (voterRole IN ('student', 'teacher')),
    value INTEGER NOT NULL CHECK (value IN (-1, 1)),
    PRIMARY KEY (reportId, voterId)
);

CREATE INDEX reports_by_creation ON reports (createdAt DESC);
CREATE INDEX reports_by_author ON reports (authorId, createdAt DESC);
CREATE INDEX reports_by_technician ON reports (technicianId, createdAt DESC);
CREATE INDEX reports_by_status ON reports (status, createdAt DESC);
CREATE INDEX comments_by_report ON comments (reportId, createdAt);
```

`institutionalId` est du texte pour préserver les zéros au début. `technicianId` vaut `NULL` avant l’affectation. `observedAt` est le texte saisi dans le formulaire, distinct de la date de création. Un nouveau signalement contient une photo JPEG encodée en texte sous la forme `data:image/jpeg;base64,…`. `User.id` identifie le profil. `Comment.id` et `Comment.reportId` existent en base pour identifier les lignes et leur signalement. Les écrans utilisent les autres champs du modèle `Comment`.

## Signatures Java

Les méthodes sont synchrones et les activités les exécutent en arrière-plan. Une liste vide se retourne avec une `List` vide. Une erreur de lecture ou d’écriture lève une exception. Utiliser des messages courts en français pour les cas attendus, comme une adresse déjà inscrite, un vote en double ou un identifiant de technicien invalide.

### AuthRepository implémente AuthData

| Méthode | Résultat et règle |
| --- | --- |
| `User login(String email, String password)` | Renvoie le profil et enregistre la session si les identifiants sont valides. Renvoie `null` si l’e-mail ou le mot de passe est incorrect. |
| `void register(String name, String email, String password, String institutionalId, String role)` | Crée un profil `student` ou `teacher` avec `verified = 0`. Le compte créé doit ensuite se connecter. |
| `User getCurrentUser()` | Relit le profil de la session et renvoie `null` si la session est absente ou si le profil a été supprimé. |
| `void logout()` | Efface l’identifiant de session. |
| `List<User> getUnverifiedUsers()` | Réservée à l’admin. Renvoie les étudiants et enseignants dont `verified = 0`, triés par nom. |
| `void verifyUser(String userId)` | Réservée à l’admin. Passe à `verified = 1` le profil étudiant ou enseignant ciblé. |

Normaliser l’e-mail avec `trim()` et `toLowerCase(Locale.ROOT)` et valider le domaine institutionnel. À l’inscription, le nom complet comporte au moins 10 caractères et un espace, le numéro d’inscription exactement 8 chiffres et le mot de passe au moins 6 caractères, comme dans le formulaire. Conserver les caractères tels quels dans le mot de passe. Enregistrer un sel aléatoire unique de 16 octets et un résultat PBKDF2-HMAC-SHA256 de 32 octets avec 600 000 itérations, encodés en Base64 dans les deux champs prévus. Conserver dans `SharedPreferences` l’identifiant de la session pour la rouvrir après un redémarrage et relire le rôle et la vérification dans SQLite.

### ReportRepository implémente ReportData

| Méthode | Résultat et règle |
| --- | --- |
| `List<Report> getReports()` | Fil accessible aux utilisateurs authentifiés, du plus récent au plus ancien. |
| `List<Report> getReportsByAuthor(String authorId)` | Signalements de l’auteur, du plus récent au plus ancien. |
| `List<Report> getReportsForAdmin()` | Pour l’admin, signalements `SUBMITTED_TO_ADMIN` ou `TO_CONFIRM`, du plus récent au plus ancien. |
| `List<Report> getReportsForTechnician(String technicianId)` | Pour le technicien connecté, ses interventions affectées, du plus récent au plus ancien. |
| `Report getReport(String reportId)` | Détail du signalement par identifiant ou `null` s’il a disparu. |
| `List<Comment> getComments(String reportId)` | Commentaires du signalement, du plus ancien au plus récent. |
| `void createReport(Report report)` | Réservée à un étudiant ou enseignant vérifié. Génère l’identifiant, la date de création et les valeurs initiales. |
| `void addComment(String reportId, String uid, String name, String text)` | Ajoute au signalement un commentaire non vide au nom du profil connecté. |
| `void vote(String reportId, String uid, String role, int value)` | Réservée aux étudiants et enseignants. Enregistre une seule voix `-1` ou `1` par utilisateur et signalement. |
| `void assignTechnician(String reportId, String technicianId)` | L’admin affecte un signalement soumis à un profil `technician`, ce qui passe le statut à `IN_PROGRESS`. |
| `void rejectReport(String reportId)` | L’admin passe un signalement soumis à `REJECTED`. |
| `void technicianFinished(String reportId)` | Le technicien affecté passe son intervention `IN_PROGRESS` à `TO_CONFIRM`. |
| `void confirmResolution(String reportId)` | L’admin passe un signalement `TO_CONFIRM` à `RESOLVED`. |

Au dépôt par un étudiant, le signalement commence en `PENDING_VALIDATION` avec un vote positif de l’auteur. Le troisième vote positif le fait passer à `SUBMITTED_TO_ADMIN`. Au dépôt par un enseignant, le signalement commence en `SUBMITTED_TO_ADMIN` avec zéro vote. Effectuer dans une transaction la création d’un rapport avec son éventuel premier vote, ainsi que l’enregistrement d’un vote avec ses compteurs et sa transition de statut. Le repository vérifie les autorisations à partir du profil de session et de l’état enregistré. Il renseigne le nom, le rôle et l’identifiant d’auteur à partir de ce profil.

## État du raccordement dans Android Studio

1. `DatabaseHelper` et les modèles sont intégrés dans leurs packages définitifs sous `app/src/main/java/com/adamOmar/fixora/`.
2. `FixoraApplication` crée `DatabaseHelper`, `AuthRepository` et `ReportRepository`, puis les expose aux activités par `getAuthRepository()` et `getReportRepository()`.
3. Les activités utilisent les interfaces `AuthData` et `ReportData`. Elles n’exécutent aucune requête SQL directe.
4. Le relais historique Firebase, ses dépendances Gradle et sa configuration sont retirés. Aucun fichier `google-services.json` n’est requis.
5. La base `fixora.db` contient les tables `users`, `reports`, `comments` et `votes`. Elle est créée localement au premier accès et persistée entre deux lancements.
6. Les tests `SqliteRepositoryIntegrationTest` et `LoginRoleNavigationTest` vérifient le parcours métier et les redirections des quatre rôles sur un émulateur.

### Comptes locaux de démonstration

| Rôle | Adresse | Mot de passe |
| --- | --- | --- |
| Administrateur | `admin@fsm.u-monastir.tn` | `Admin123!` |
| Technicien | `technicien1@fsm.u-monastir.tn` | `Tech123!` |
| Étudiant | `etudiant@fsm.u-monastir.tn` | `Student123!` |
| Enseignant | `enseignant@fsm.u-monastir.tn` | `Teacher123!` |

Les identifiants internes `tech_1` et `tech_2` désignent les deux techniciens initiaux. Ces comptes servent à la démonstration locale et ne doivent pas être utilisés comme comptes de production.

SQLite conserve les données sur chaque appareil. Les données qui étaient hébergées dans Firebase ne sont pas importées automatiquement.

## Recette après intégration

| Test | Résultat à observer sur le même appareil |
| --- | --- |
| Inscrire un enseignant | Confirmation, retour à la connexion et profil à vérifier côté admin. |
| Se connecter avec un mauvais mot de passe puis le bon | Message de refus, puis ouverture du fil. |
| Se connecter comme admin puis comme technicien | Ouverture de l’espace correspondant. Retour Android vers le fil et accès à la déconnexion. |
| Tenter de publier avec le nouveau compte, puis le vérifier comme admin | Publication refusée avant vérification et permise après. Le profil disparaît de la liste à vérifier. |
| Publier comme enseignant avec une photo | Confirmation, retour au fil, photo et statut « À traiter ». Le signalement apparaît aussi dans le profil de l’auteur. |
| Ouvrir le détail et ajouter un commentaire | Titre, description, lieu, date, photo, statut et commentaire visibles. |
| Publier comme étudiant et faire voter deux autres comptes | Un vote au dépôt, refus du doublon, progression vers la file admin au troisième vote positif. |
| Affecter un technicien comme admin | « En cours » dans le fil et intervention visible dans l’espace du technicien affecté. |
| Marquer l’intervention terminée comme technicien, puis confirmer comme admin | Statut « À confirmer », puis « Résolu ». |
| Rejeter un autre signalement soumis | Le signalement sort de la file admin et affiche « Rejeté » dans son détail. |
| Fermer et relancer l’application, puis répéter en mode avion | Session restaurée, signalements, commentaires et statuts toujours présents. La connexion et les opérations locales restent accessibles hors ligne. |
