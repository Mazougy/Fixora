<div align="center">

# Fixora

**Signalez, suivez et résolvez les problèmes de maintenance du campus.**

Application Android native · Faculté des sciences de Monastir

![Android](https://img.shields.io/badge/Android-8.1%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-11-007396?logo=openjdk&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-hors%20ligne-003B57?logo=sqlite&logoColor=white)
![Langues](https://img.shields.io/badge/langues-FR%20%C2%B7%20EN%20%C2%B7%20AR-1D4ED8)

*English: Fixora is an offline-first Android app (Java + SQLite) where students and teachers report campus maintenance issues with photos, and admins and technicians handle them through to resolution.*

</div>

---

## Le principe

Une lampe grillée, une fuite, une porte cassée : un étudiant ou un enseignant publie un signalement avec photo. La communauté le soutient par ses votes, l'administration l'affecte à un technicien, le technicien intervient, puis l'administration confirme la résolution.

Tout fonctionne **sans connexion Internet** : les données sont stockées dans une base SQLite locale.

## Parcours d'un signalement

```text
Publié ──► Validé par 3 votes* ──► Affecté à un technicien ──► À confirmer ──► Résolu
                │                                                  │
                └──► Rejeté par l'admin                            └──► Rouvert (En cours)
```

\* Pour un signalement d'étudiant, il faut 3 votes positifs (le sien compte pour un) avant de passer à l'administration. Un signalement d'enseignant arrive directement chez l'administration.

## Quatre rôles

| Rôle | Ce qu'il peut faire |
| --- | --- |
| **Étudiant** | Publier (après vérification du profil), commenter, voter, consulter les profils publics |
| **Enseignant** | Comme l'étudiant, sans file de validation par votes |
| **Technicien** | Voir ses interventions, ouvrir le détail, signaler la fin du travail |
| **Administrateur** | Vérifier ou rejeter les comptes, choisir les rôles, affecter les techniciens, confirmer ou rouvrir une résolution, modérer commentaires et signalements |

## Fonctionnalités

- **Compte local sécurisé** : mots de passe hachés en PBKDF2-HMAC-SHA256 avec sel, session restaurée au redémarrage.
- **Fil de signalements** : votes, commentaires, détails, statut en toutes lettres.
- **Formulaire guidé** : sélecteurs de date et d'heure, photo facultative (compressée avant stockage).
- **Profils publics limités** au nom, au rôle et au badge ; un technicien n'expose que ses interventions résolues.
- **Paramètres** : modification du nom et de l'e-mail, thème clair ou sombre, interface en français, anglais ou arabe (RTL inclus).
- **Espace administrateur** : comptes, annuaire des techniciens, catalogue complet des signalements.

## Démarrage rapide

**Prérequis** : Android Studio récent, SDK Android 37, JDK 25. Appareil ou émulateur sous Android 8.1 (API 27) ou plus.

```bash
git clone https://github.com/Mazougy/Fixora.git
```

1. Ouvrir le dossier `Fixora` dans Android Studio et laisser Gradle se synchroniser.
2. Lancer le module `app`.
3. Se connecter avec l'un des comptes de démonstration ci-dessous.

Aucun serveur, aucune clé API et aucun `google-services.json` ne sont nécessaires.

### Comptes de démonstration

Créés à la première ouverture de la base locale.

| Rôle | Adresse | Mot de passe |
| --- | --- | --- |
| Administrateur | `admin@fsm.u-monastir.tn` | `Admin123!` |
| Technicien | `technicien1@fsm.u-monastir.tn` | `Tech123!` |
| Étudiant | `etudiant@fsm.u-monastir.tn` | `Student123!` |
| Enseignant | `enseignant@fsm.u-monastir.tn` | `Teacher123!` |

> Ces comptes servent uniquement à la démonstration. Pour repartir d'une base vide, désinstaller puis réinstaller l'application.

### Scénario de démo en 2 minutes

1. S'inscrire comme enseignant, puis se connecter en **admin** pour vérifier le compte.
2. Se reconnecter en enseignant et **publier** un signalement avec photo.
3. En admin, **affecter** le signalement à un technicien.
4. En **technicien**, marquer l'intervention terminée.
5. En admin, **confirmer** la résolution. Activer le mode avion et relancer l'application : tout est conservé.

## Architecture

```text
Activités Java + layouts XML
        ↓
AuthData / ReportData        (interfaces)
        ↓
AuthRepository / ReportRepository   (droits et règles métier)
        ↓
DatabaseHelper               (SQL)
        ↓
fixora.db                    (SQLite locale)
```

Les activités ne parlent qu'aux repositories. Les requêtes SQL restent dans `DatabaseHelper`, et les repositories vérifient les autorisations et les règles métier.

| Élément | Emplacement |
| --- | --- |
| Écrans | `app/src/main/java/com/adamOmar/fixora/*Activity.java` |
| Base de données | `app/src/main/java/com/adamOmar/fixora/database/DatabaseHelper.java` |
| Règles métier | `app/src/main/java/com/adamOmar/fixora/repositories/` |
| Sécurité et session | `utils/PasswordUtils.java`, `utils/SessionManager.java` |
| Contrat SQLite (schéma v7) | [docs/CONTRAT_SQLITE.md](docs/CONTRAT_SQLITE.md) |
| Présentation du projet | [docs/PRESENTATION.md](docs/PRESENTATION.md) |

## Compiler et tester

```bash
./gradlew :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest   # nécessite un appareil ou un émulateur
```

Les tests instrumentés couvrent notamment l'inscription et la connexion, les redirections par rôle, les signalements, commentaires et votes, la vérification et la suppression des comptes, le contrôle final d'une intervention, la persistance après réouverture et la migration de la base v1 vers v2.

## Limites connues

- La base est **locale à chaque appareil** : il n'y a pas de synchronisation entre téléphones.
- Les photos sont compressées en JPEG et stockées dans la base ; elles sont pensées pour un usage de campus, pas pour un très grand volume.

## Équipe

- **Adam** : activités Java, layouts XML, navigation, intégration des repositories et validation de l'interface.
- **Omar** : schéma SQLite, `DatabaseHelper`, authentification locale, opérations CRUD et règles métier.

Le dossier [`BD/`](BD/README_INTEGRATION.txt) conserve la note de transmission d'Omar.

## Licence

Le projet inclut la police Inter, sous licence SIL OFL ([texte](app/src/main/assets/licenses/inter-OFL.txt)).
