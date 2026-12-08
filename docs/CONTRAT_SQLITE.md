# Contrat SQLite de Fixora

Ce contrat relie les activités Android d’Adam à la couche SQLite d’Omar. Les interfaces Java définissent les signatures utilisées par les écrans. Le schéma et les signatures ci-dessous sont intégrés et validés par les tests instrumentés du projet. [AuthData.java](../app/src/main/java/com/adamOmar/fixora/repositories/AuthData.java) · [ReportData.java](../app/src/main/java/com/adamOmar/fixora/repositories/ReportData.java)

```text
Activités Java et layouts XML → AuthRepository et ReportRepository → DatabaseHelper → fixora.db
```

## Base v7

Utiliser le fichier `fixora.db`, version 7, avec `SQLiteOpenHelper`. Activer les clés étrangères dans `onConfigure` avec `db.setForeignKeyConstraintsEnabled(true)`. Dans les modèles Java, les identifiants restent des `String` et `createdAt` reste un `Date`. Stocker `createdAt` en millisecondes Unix et faire la conversion dans le repository. Générer un UUID texte pour chaque nouvel utilisateur, signalement et commentaire.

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
    verificationStatus TEXT NOT NULL DEFAULT 'PENDING'
        CHECK (verificationStatus IN ('PENDING', 'VERIFIED', 'REJECTED')),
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

`institutionalId` est du texte pour préserver les zéros au début. `technicianId` vaut `NULL` avant l’affectation. `observedAt` conserve la date et l’heure du constat au format local `yyyy-MM-dd'T'HH:mm:ss`. Les anciennes valeurs textuelles restent lisibles. `photoUrl` vaut une chaîne vide lorsque l’utilisateur ne choisit aucune photo. Sinon, elle contient une image JPEG sous la forme `data:image/jpeg;base64,…`. `User.id` identifie le profil. `Comment.id` et `Comment.reportId` identifient les lignes de commentaire et leur signalement.

Les valeurs de `verificationStatus` signifient `PENDING` pour une demande à contrôler, `VERIFIED` pour un compte reconnu réel et `REJECTED` pour un compte refusé. Le champ historique `verified` reste synchronisé avec ce statut pour compatibilité. Seuls les profils `student` et `teacher` passent par la vérification initiale. L’attribution des rôles `technician` et `admin` exige un compte vérifié. Le dernier administrateur est protégé et un administrateur ne peut pas modifier son propre rôle ni supprimer son propre compte.

## Signatures Java

Les méthodes sont synchrones et les activités les exécutent en arrière-plan. Une liste vide se retourne avec une `List` vide. Une erreur de lecture ou d’écriture lève une exception. Utiliser des messages courts en français pour les cas attendus, comme une adresse déjà inscrite, un vote en double ou un identifiant de technicien invalide.

### AuthRepository implémente AuthData

| Méthode | Résultat et règle |
| --- | --- |
| `User login(String email, String password)` | Renvoie le profil et enregistre la session si les identifiants sont valides. Renvoie `null` si l’e-mail ou le mot de passe est incorrect. |
| `void register(String name, String email, String password, String institutionalId, String role)` | Crée un profil `student` ou `teacher` avec `verified = 0`. Le compte créé doit ensuite se connecter. |
| `User getCurrentUser()` | Relit le profil de la session et renvoie `null` si la session est absente ou si le profil a été supprimé. |
| `void logout()` | Efface l’identifiant de session. |
| `List<User> getUnverifiedUsers()` | Réservée à l’admin. Renvoie les étudiants et enseignants dont `verificationStatus = PENDING`, triés par nom. |
| `List<User> getUsersForAdmin()` | Réservée à l’admin. Renvoie tous les profils avec priorité aux comptes en attente, puis vérifiés et refusés. |
| `List<User> getTechniciansForAdmin()` | Réservée à l’admin. Renvoie les techniciens disponibles pour une affectation. |
| `User getPublicUser(String userId)` | Réservée aux utilisateurs connectés. Renvoie les informations publiques limitées au nom, au rôle et au statut de vérification. Renvoie `null` pour un administrateur ou un identifiant inconnu. |
| `void updateProfile(String userId, String fullName, String email)` | Modifie uniquement le profil connecté. Le nouvel e-mail doit être institutionnel et unique. Le nom est propagé aux signalements et commentaires existants. |
| `void verifyUser(String userId)` | Réservée à l’admin. Passe le profil étudiant ou enseignant ciblé à `verified = 1` et `verificationStatus = VERIFIED`. |
| `void rejectUser(String userId)` | Réservée à l’admin. Passe le profil étudiant ou enseignant ciblé à `verified = 0` et `verificationStatus = REJECTED`. |
| `void promoteToTechnician(String userId)` | Réservée à l’admin. Alias métier de `updateUserRole(userId, "technician")`. |
| `void updateUserRole(String userId, String role)` | Réservée à l’admin. Accepte `student`, `teacher`, `technician` ou `admin`. Refuse de modifier le rôle de l’admin connecté, un compte non vérifié vers `technician` ou `admin`, et la rétrogradation du dernier administrateur. |
| `void deleteUser(String userId)` | Réservée à l’admin. Refuse la suppression de l’admin connecté, du dernier administrateur et de tout compte référencé par un signalement, un commentaire, un vote ou une affectation. Un compte sans historique est supprimé définitivement. |

Normaliser l’e-mail avec `trim()` et `toLowerCase(Locale.ROOT)` et valider le domaine institutionnel. À l’inscription, le nom complet comporte au moins 10 caractères et un espace, le numéro d’inscription exactement 8 chiffres et le mot de passe au moins 6 caractères, comme dans le formulaire. Conserver les caractères tels quels dans le mot de passe. Enregistrer un sel aléatoire unique de 16 octets et un résultat PBKDF2-HMAC-SHA256 de 32 octets avec 150 000 itérations versionnées, encodé en Base64. Les anciens hachages à 600 000 itérations restent acceptés et sont convertis automatiquement après une connexion réussie. Conserver dans `SharedPreferences` l’identifiant de la session pour la rouvrir après un redémarrage et relire le rôle et la vérification dans SQLite.

### ReportRepository implémente ReportData

| Méthode | Résultat et règle |
| --- | --- |
| `List<Report> getReports()` | Fil accessible aux utilisateurs authentifiés, du plus récent au plus ancien. |
| `List<Report> getReportsByAuthor(String authorId)` | Signalements de l’auteur, du plus récent au plus ancien. |
| `List<Report> getReportsForAdmin()` | File d’actions de l’admin, limitée aux signalements `SUBMITTED_TO_ADMIN` ou `TO_CONFIRM`, du plus récent au plus ancien. |
| `List<Report> getAllReportsForAdmin()` | Catalogue complet de l’admin. Renvoie tous les signalements, en priorisant `TO_CONFIRM`, puis `SUBMITTED_TO_ADMIN`, `IN_PROGRESS`, `PENDING_VALIDATION` et `RESOLVED`. |
| `List<Report> getCompletedReportsForTechnician(String technicianId)` | Profil public d’un technicien connecté. Renvoie uniquement les signalements `RESOLVED` qui lui sont affectés. |
| `List<Report> getReportsForTechnician(String technicianId)` | Pour le technicien connecté, ses interventions affectées, du plus récent au plus ancien. |
| `Report getReport(String reportId)` | Détail du signalement par identifiant ou `null` s’il a disparu. |
| `List<Comment> getComments(String reportId)` | Commentaires du signalement, du plus ancien au plus récent. |
| `void createReport(Report report)` | Réservée à un étudiant ou enseignant vérifié. Génère l’identifiant, la date de création et les valeurs initiales. |
| `void addComment(String reportId, String uid, String name, String text)` | Ajoute au signalement un commentaire non vide au nom du profil connecté. Autorisé aux étudiants, enseignants et administrateurs. Le rôle technicien est refusé. |
| `void deleteComment(String commentId)` | Réservée à l’admin. Supprime définitivement le commentaire sélectionné, par exemple pour modération d’un contenu inapproprié. |
| `void deleteReport(String reportId)` | Autorise l’admin et l’auteur du signalement. Supprime définitivement le signalement et, par cascade SQLite, ses commentaires et ses votes. |
| `void vote(String reportId, String uid, String role, int value)` | Réservée aux étudiants et enseignants, à l’exception de l’auteur du signalement. `1` ajoute un vote positif une seule fois et `0` retire ce vote. La flèche négative reste désactivée tant que l’utilisateur n’a pas voté, puis elle lui permet de retirer sa voix. Chaque utilisateur peut ainsi ajouter, retirer et réajouter son vote autant de fois qu’il le souhaite. |
| `void assignTechnician(String reportId, String technicianId)` | L’admin affecte un signalement `PENDING_VALIDATION` ou `SUBMITTED_TO_ADMIN` à un profil `technician`, ce qui passe immédiatement le statut à `IN_PROGRESS` et crée l’intervention visible par le technicien. |
| `void rejectReport(String reportId)` | L’admin passe un signalement soumis à `REJECTED`. |
| `void technicianFinished(String reportId)` | Le technicien affecté passe son intervention `IN_PROGRESS` à `TO_CONFIRM`. |
| `void confirmResolution(String reportId)` | L’admin confirme après contrôle réel un signalement `TO_CONFIRM`, qui passe à `RESOLVED`. |
| `void reopenResolution(String reportId)` | L’admin renvoie au technicien un signalement `TO_CONFIRM` dont le problème persiste. Le statut repasse à `IN_PROGRESS`. |

Au dépôt par un étudiant, le signalement commence en `PENDING_VALIDATION` avec un vote positif initial. Deux votes positifs d’autres utilisateurs le font passer à `SUBMITTED_TO_ADMIN` lorsque le total atteint trois. Au dépôt par un enseignant, le signalement commence directement en `SUBMITTED_TO_ADMIN` avec le même vote positif initial. L’auteur ne peut pas ajouter ou modifier un vote supplémentaire sur son propre signalement. Effectuer dans une transaction la création du signalement, son vote initial et les compteurs recalculés depuis la table `votes`. Le repository vérifie les autorisations à partir du profil de session et de l’état enregistré. Il renseigne le nom, le rôle et l’identifiant d’auteur à partir de ce profil. La photo du constat est facultative.

Les statuts `PENDING_VALIDATION`, `SUBMITTED_TO_ADMIN`, `IN_PROGRESS`, `TO_CONFIRM`, `RESOLVED` et `REJECTED` sont affichés à tous les utilisateurs connectés dans le fil et le détail. L’administrateur contrôle physiquement l’intervention après le passage du technicien avant de la clôturer ou de la renvoyer.

## Migration v1 vers v2

La mise à jour conserve les comptes existants. `onUpgrade` ajoute la colonne `verificationStatus` avec la valeur par défaut `PENDING`, puis convertit les utilisateurs dont `verified = 1` en `VERIFIED`. La migration v7 garantit un vote initial positif de l’auteur pour chaque signalement et recalcule les compteurs. Les comptes, signalements et commentaires sont conservés.

## État du raccordement dans Android Studio

1. `DatabaseHelper` et les modèles sont intégrés dans leurs packages définitifs sous `app/src/main/java/com/adamOmar/fixora/`.
2. `FixoraApplication` crée `DatabaseHelper`, `AuthRepository` et `ReportRepository`, puis les expose aux activités par `getAuthRepository()` et `getReportRepository()`.
3. Les activités utilisent les interfaces `AuthData` et `ReportData`. Elles n’exécutent aucune requête SQL directe.
4. Le relais historique Firebase, ses dépendances Gradle et sa configuration sont retirés. Aucun fichier `google-services.json` n’est requis.
5. La base `fixora.db` contient les tables `users`, `reports`, `comments` et `votes`. Elle est créée localement au premier accès et persistée entre deux lancements.
6. `SettingsActivity` gère le thème sombre persistant, les langues français, anglais et arabe, ainsi que la modification du nom et de l’e-mail.
7. `UserProfileActivity` affiche un profil public limité au nom, au rôle et au badge de vérification. Un étudiant ou enseignant montre ses publications, un technicien montre uniquement ses interventions `RESOLVED`, et un administrateur n’a pas de profil public.
8. `AdminActivity` sépare la gestion des comptes de l’annuaire des techniciens et du catalogue complet des signalements. Chaque carte de signalement affiche son identifiant et le technicien éventuellement affecté. Un signalement sans technicien peut être affecté directement. L’admin peut aussi supprimer un signalement.
9. Dans le détail d’un signalement, chaque commentaire affiche uniquement le nom de son auteur. L’admin dispose d’un bouton de suppression par commentaire. Le formulaire d’écriture est masqué aux techniciens.
10. Les tests `SqliteRepositoryIntegrationTest` et `LoginRoleNavigationTest` vérifient le parcours métier, les rôles, les suppressions protégées, les profils, la migration et les redirections des quatre rôles sur un émulateur.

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
| Choisir une date et une heure dans les sélecteurs puis publier sans photo | Confirmation, retour au fil, date formatée et statut initial attendu. Un second signalement avec photo, puis retrait de la photo, doit aussi fonctionner. |
| Modifier le nom et l’e-mail dans Paramètres | Le profil et les anciennes publications affichent le nouveau nom. La connexion utilise le nouvel e-mail. |
| Changer le thème et la langue depuis la connexion puis après connexion | Les trois langues s’appliquent, l’arabe passe en RTL et le thème choisi reste actif après redémarrage. |
| Vérifier un compte réel puis choisir son rôle | Le badge devient visible, la liste de rôles permet de choisir étudiant, enseignant, technicien ou admin, puis le rôle est actualisé après confirmation. |
| Supprimer un faux compte | Un compte sans historique disparaît. Un compte lié à un signalement, commentaire, vote ou affectation est conservé avec un message explicite. |
| Rejeter un faux compte | Le badge « non réel » apparaît aux utilisateurs et la publication reste refusée. |
| Ouvrir le détail et ajouter un commentaire | Titre, description, lieu, date, photo, statut et commentaire visibles. Le commentaire affiche le nom de son auteur. Le technicien consulte les commentaires sans pouvoir en ajouter. |
| Se connecter comme admin puis supprimer un commentaire et un signalement | Chaque suppression demande confirmation. Le commentaire disparaît immédiatement. Le signalement supprimé disparaît du fil et entraîne la suppression de ses commentaires et votes. |
| Publier comme étudiant et faire voter deux autres comptes | Le signalement démarre à un vote initial. L’auteur ne peut pas ajouter un autre vote et la progression vers la file admin intervient lorsque deux votes extérieurs portent le total à trois. |
| Ouvrir le panneau techniciens de l’admin puis affecter un technicien | Tous les techniciens et tous les signalements sont affichés avec leurs identifiants. Un signalement en validation ou soumis à l’admin est affectable. « En cours » apparaît dans le fil et l’intervention est visible dans l’espace du technicien choisi. |
| Marquer l’intervention terminée comme technicien, puis confirmer comme admin | Statut « À confirmer » visible par tous, puis « Résolu » après contrôle. Tester aussi le retour en « En cours » lorsque le problème persiste, puis vérifier que le profil public du technicien affiche seulement l’intervention résolue. |
| Rejeter un autre signalement soumis | Le signalement sort de la file admin et affiche « Rejeté » dans son détail. |
| Fermer et relancer l’application, puis répéter en mode avion | Session restaurée, signalements, commentaires et statuts toujours présents. La connexion et les opérations locales restent accessibles hors ligne. |
