FIXORA — BACKEND & SQLITE (OMAR)
================================

Ce dossier contient les fichiers de la couche SQLite/backend à transmettre au collègue chargé des activités Android et des interfaces.

ARBORESCENCE
app/src/main/java/com/adamOmar/fixora/
  FixoraApplication.java
  database/DatabaseHelper.java
  models/Comment.java, Report.java, User.java
  repositories/AuthData.java, AuthRepository.java, ReportData.java, ReportRepository.java
  utils/AppExecutor.java, Constants.java, ImageUtils.java, PasswordUtils.java, SessionManager.java
CONTRAT_SQLITE.md

INTEGRATION
1. Copier les dossiers/fichiers en conservant exactement les packages et chemins indiqués dans le projet Android.
2. Vérifier que AndroidManifest.xml déclare FixoraApplication dans la balise application : android:name=".FixoraApplication". Ne pas remplacer le Manifest complet : fusionner uniquement cette configuration si nécessaire.
3. Les écrans doivent accéder aux repositories via l'instance FixoraApplication (getAuthRepository(), getReportRepository()) et utiliser les interfaces AuthData et ReportData.
4. Respecter les signatures définies dans CONTRAT_SQLITE.md. Les opérations des repositories sont synchrones : les appeler depuis un thread d'arrière-plan, comme le prévoit le contrat.
5. Garder les modèles User, Report et Comment fournis ici compatibles avec les activités/adapters.
6. Vérifier les dépendances de l'application pour ImageUtils (Glide) et les imports Android. Ne pas supprimer une dépendance requise par le reste du projet.
7. La base fixora.db est créée localement au premier accès. Les données ne sont pas synchronisées entre plusieurs téléphones.

COMPTES DE DÉMONSTRATION
DatabaseHelper initialise des profils de démonstration lors de la création initiale de la base. Les identifiants de test sont définis dans seedDefaultUsers() dans DatabaseHelper.java. Utiliser ces comptes uniquement pour la démonstration locale et ne pas les conserver comme comptes de production.

IMPORTANT
Ce paquet est une extraction ciblée de la version Fixora_SQLite_Final fournie. Il ne contient pas les Activities, layouts XML, adapters ni le projet Gradle complet. Le collègue doit conserver ses propres fichiers UI et les raccorder aux interfaces/repositories fournis. Le contrat inclus est la référence commune pour les signatures et règles métier.
