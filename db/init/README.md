Les fichiers .sql de ce dossier sont exécutés par MySQL au premier démarrage (volume vide), par ordre alphabétique :
01_schema.sql (structure), 02_seed.sql (données de test, utilisées par les tests Bruno)
puis 03_demo.sql (données de démonstration : 40 membres de plus, 24 événements, 18 sujets de forum,
inscriptions, listes d'attente, likes, commentaires et notifications ; mot de passe "password" pour tous).
03_demo.sql ne modifie pas les données de 02_seed.sql : les tests Bruno restent valables.
Pour les rejouer : docker compose down -v  puis  docker compose up -d
Les changements de structure pour les nouvelles bases se font dans `01_schema.sql`.

Pour mettre à jour une base existante en conservant ses données, exécuter le script
correspondant de `db/migrations` dans phpMyAdmin (onglet SQL, base `alumni`).
Pour les autres diplômes, appliquer `02_autres_diplomes.sql` une fois avant de
redémarrer le backend. Les nouvelles bases disposent déjà de ces colonnes.
