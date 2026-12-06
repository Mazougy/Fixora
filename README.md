# Fixora

Fixora est une application Android en Java pour signaler les problèmes de maintenance de la Faculté des sciences de Monastir. Les étudiants et enseignants publient des signalements avec photo. L’administrateur vérifie les profils, affecte les interventions et confirme leur résolution après le passage du technicien.

L’application fonctionne avec SQLite sur l’appareil. Une fois la base créée, la connexion, la publication, les commentaires, les votes et la gestion des interventions restent disponibles sans connexion Internet.

## Fonctionnalités

- Connexion et inscription locale avec mots de passe hachés en PBKDF2.
- Redirection selon le rôle `student`, `teacher`, `admin` ou `technician`.
- Fil des signalements, votes, commentaires et détails.
- Date et heure choisies avec des sélecteurs et photo de constat facultative.
- Profils publics limités au nom, au rôle et au badge. Le technicien expose seulement ses interventions résolues et l’administrateur n’a pas de profil public.
- Modification du nom et de l’e-mail dans Paramètres.
- Thème clair ou sombre persistant et interface en français, anglais ou arabe avec RTL.
- Gestion des comptes par l’administrateur avec vérification, choix du rôle, rejet et suppression sécurisée des comptes sans historique.
- Annuaire des techniciens, catalogue complet des signalements avec identifiants et affectation par liste puis confirmation.
- Prise en charge par le technicien et contrôle final par l’admin.
- Restauration de la session et conservation des données après fermeture de l’application.

## Architecture

```text
Activités Java + layouts XML
        ↓
AuthData / ReportData
        ↓
AuthRepository / ReportRepository
        ↓
DatabaseHelper
        ↓
fixora.db (SQLite locale)
```

Les activités appellent les repositories. Les requêtes SQL restent dans `DatabaseHelper`, et les repositories vérifient les autorisations et les règles métier. [Contrat SQLite](docs/CONTRAT_SQLITE.md)

Les fichiers principaux de la couche locale se trouvent dans :

- `app/src/main/java/com/adamOmar/fixora/database/DatabaseHelper.java`
- `app/src/main/java/com/adamOmar/fixora/repositories/`
- `app/src/main/java/com/adamOmar/fixora/utils/PasswordUtils.java`
- `app/src/main/java/com/adamOmar/fixora/utils/SessionManager.java`

## Ouvrir le projet dans Android Studio

```bash
git clone --branch android-sqlite-ui https://github.com/Mazougy/Fixora.git
```

1. Ouvrir le dossier `Fixora` dans Android Studio avec le SDK Android 37 et le JDK 25.
2. Synchroniser Gradle puis lancer le module `app` sur un appareil ou un émulateur Android 8.1 ou plus récent.
3. Aucun fichier Firebase ni `google-services.json` n’est nécessaire.

## Compiler et tester

```bash
./gradlew :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

Les tests instrumentés couvrent l’inscription, la connexion, le refus d’un mauvais mot de passe, les redirections par rôle, les signalements, les commentaires, les votes, la vérification des comptes, le changement de rôle, la suppression sécurisée, l’accès de l’admin à tous les signalements, le filtrage du profil public technicien, le contrôle final d’une intervention, la persistance après réouverture de SQLite et la migration d’une base v1 vers v2.

## Comptes de démonstration

Ces comptes sont créés uniquement lors de la première création de la base locale.

| Rôle | Adresse | Mot de passe |
| --- | --- | --- |
| Administrateur | `admin@fsm.u-monastir.tn` | `Admin123!` |
| Technicien | `technicien1@fsm.u-monastir.tn` | `Tech123!` |
| Étudiant | `etudiant@fsm.u-monastir.tn` | `Student123!` |
| Enseignant | `enseignant@fsm.u-monastir.tn` | `Teacher123!` |

Pour repartir d’une base vide sur un appareil de développement, désinstaller puis réinstaller l’application. La base est locale à chaque appareil et n’est pas synchronisée entre plusieurs téléphones.

## Répartition du travail

- **Adam** : activités Java, layouts XML, navigation, intégration des repositories et validation de l’interface.
- **Omar** : schéma SQLite, `DatabaseHelper`, authentification locale, opérations CRUD et règles métier des repositories.

Le dossier [`BD/`](BD/README_INTEGRATION.txt) conserve la note de transmission fournie par Omar. La présentation du projet est dans [docs/PRESENTATION.md](docs/PRESENTATION.md).
