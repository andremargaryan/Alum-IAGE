Les fichiers .sql de ce dossier sont exécutés par MySQL au premier démarrage (volume vide), par ordre alphabétique :
01_schema.sql (structure), 02_seed.sql (données de test, utilisées par les tests Bruno)
puis 03_demo.sql (données de démonstration : 40 membres de plus, 24 événements, 18 sujets de forum,
inscriptions, listes d'attente, likes, commentaires et notifications ; mot de passe "password" pour tous).
03_demo.sql ne modifie pas les données de 02_seed.sql : les tests Bruno restent valables.
Pour les rejouer : docker compose down -v  puis  docker compose up -d
Toute modif de structure : modifier 01_schema.sql (ou exporter depuis phpMyAdmin), commit, puis chacun fait down -v / up -d.

Base déjà créée et nouvelle table ajoutée au schéma : plutôt que tout effacer avec down -v,
exécuter le script correspondant de db/migrations dans phpMyAdmin (onglet SQL, base alumni).
