# Fixora · Trame de présentation

## 1. Le problème sur le campus

Fixora centralise les problèmes de maintenance signalés à la Faculté des sciences de Monastir. Un étudiant ou un enseignant décrit un problème et joint une photo. L’administration vérifie les profils et affecte les interventions. Le technicien traite son intervention et l’administration confirme la résolution.

## 2. Les trois espaces

- **Utilisateur** · Consulter le fil, publier après vérification du profil, commenter et voter.
- **Administrateur** · Vérifier ou supprimer les comptes, choisir leur rôle, consulter tous les techniciens et signalements avec leurs identifiants, affecter une intervention et confirmer sa résolution.
- **Technicien** · Consulter les interventions affectées, ouvrir un détail et signaler la fin du travail.

Les actions principales reprennent le bleu `#1D4ED8` en mode clair. Les titres en bleu nuit et les fonds pâles structurent les formulaires et les cartes. Les statuts restent écrits en toutes lettres. En mode sombre, le bleu clair `#A8C7FF` sert aux actions sur un fond bleu nuit. [Palette XML](../app/src/main/res/values/colors.xml)

## 3. Du bouton à la base

Dans `activity_create_report.xml`, le bouton « Publier » correspond à `btnSubmitReport`. Dans `CreateReportActivity.java`, `findViewById` récupère le bouton, puis `setOnClickListener` appelle la validation du formulaire. L’activité prépare un objet `Report` et demande son enregistrement au repository.

```text
Clic sur Publier → CreateReportActivity → ReportRepository → DatabaseHelper → SQLite
```

Le résultat revient à l’activité, qui affiche la confirmation. À son retour, le fil relit les signalements dans `onStart`. Pour ouvrir un détail, un `Intent` transmet seulement l’identifiant `reportId` à l’activité suivante.

## 4. La base et le travail en équipe

Les relations principales relient un utilisateur à ses signalements et un signalement à ses commentaires et à ses votes. La paire `reportId` et `voterId` garantit un seul vote d’un utilisateur par signalement. Adam est responsable des écrans et Omar de la base et des repositories. Leur contrat fixe les noms des méthodes, des champs et des statuts. [Contrat SQLite](CONTRAT_SQLITE.md)

SQLite fonctionne localement. Pour la démonstration, les trois profils utilisent le même émulateur.

## 5. Démonstration après le raccordement SQLite

Inscrire un compte enseignant, vérifier le compte avec le profil admin, puis publier un signalement avec une photo. Le retrouver dans le fil, ajouter un commentaire et l’affecter au technicien. Terminer l’intervention avec le profil technicien et confirmer la résolution avec l’admin. Quitter et relancer l’application en mode avion pour afficher le statut et le commentaire enregistrés.

## Références de cours

- Le chapitre 3 décrit le cycle de vie d’une activité, notamment `onCreate` et `onStart`.
- Les chapitres 4 et 5 couvrent les layouts XML, les identifiants de vues et les widgets comme `EditText`, `Button` et `TextView`.
- Le chapitre 6 présente les `Intent` explicites et les valeurs transmises avec `putExtra`.
