-- The schedule's event where a compo is held, often a block of several compos. Its time is the compo's on the Compos
-- page. No foreign key: sync copies compos before events, and an id whose event is gone reads as none.
ALTER TABLE compo
    ADD COLUMN event_id uuid;
