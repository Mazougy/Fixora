# Fixora

Fixora est une application Android en Java pour signaler les problèmes de maintenance à la Faculté des sciences de Monastir. Les étudiants et enseignants publient des signalements avec photo. L’administrateur affecte les interventions et confirme leur résolution après le passage du technicien.

## Projet Android

La branche de travail `android-sqlite-ui` contient les écrans Android et les interfaces Java qui serviront au raccordement SQLite. La version actuelle utilise un relais Firebase pendant l’intégration de la base locale. [Branche Android](https://github.com/Mazougy/Fixora/tree/android-sqlite-ui)

- **Adam** travaille sur les activités Java, les interfaces XML et la navigation.
- **Omar** travaille sur `DatabaseHelper`, l’authentification locale et les repositories SQLite. [Contrat SQLite](https://github.com/Mazougy/Fixora/blob/android-sqlite-ui/docs/CONTRAT_SQLITE.md)

## Ouvrir le projet dans Android Studio

```bash
git clone --branch android-sqlite-ui https://github.com/Mazougy/Fixora.git
```

1. Ouvrir le dossier `Fixora` dans Android Studio avec le SDK Android 37 et un JDK 25 pour Gradle.
2. Tant que le relais Firebase est actif, placer le fichier `google-services.json` du projet Firebase de développement dans `app/`. L’identifiant de l’application Android est `com.adamOmar.fixora`.
3. Synchroniser Gradle puis lancer le module `app` sur un appareil ou un émulateur Android 8.1 ou plus récent.

La présentation suit le parcours d’un signalement et le partage du travail entre les deux membres. [Trame de présentation](https://github.com/Mazougy/Fixora/blob/android-sqlite-ui/docs/PRESENTATION.md)
