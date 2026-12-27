-- Everyone is a normal USER, old customers too.
-- Nobody becomes ADMIN by accident.
ALTER TABLE customer ADD COLUMN role TEXT NOT NULL DEFAULT 'USER';
