-- À exécuter une seule fois sur une base alumni déjà initialisée.
-- Les cursus MIAGE existants conservent leurs établissements et parcours.
USE alumni;

ALTER TABLE formation
    MODIFY COLUMN etablissement_id INT UNSIGNED NULL,
    ADD COLUMN intitule_diplome VARCHAR(150) NULL AFTER parcours_id,
    ADD COLUMN etablissement_libre VARCHAR(150) NULL AFTER intitule_diplome,
    ADD CONSTRAINT ck_formation_origine CHECK (
        (etablissement_id IS NOT NULL AND intitule_diplome IS NULL AND etablissement_libre IS NULL)
        OR (etablissement_id IS NULL AND parcours_id IS NULL
            AND intitule_diplome IS NOT NULL AND etablissement_libre IS NOT NULL)
    );
