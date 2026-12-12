-- RDV-05 : le motif d'une annulation est conservé avec sa date.
ALTER TABLE rendez_vous ADD COLUMN motif_annulation text;
ALTER TABLE rendez_vous ADD COLUMN annule_le timestamptz;
