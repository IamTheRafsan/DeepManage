-- V5: Repair `mobile` on outlet and warehouse.
--
-- Both entities map `mobile` as String, but the columns are varbinary(255)
-- holding Java-serialised java.lang.Integer objects (stream header ACED0005) --
-- left over from when the field was an Integer. ddl-auto=update never alters an
-- existing column's type, so the drift survived silently. ddl-auto=validate
-- (introduced with the Flyway switch) correctly refuses to start against it:
--
--   Schema-validation: wrong column type encountered in column [mobile] in
--   table [outlet]; found [varbinary], but expecting [varchar(255)]
--
-- The value is recoverable: java.lang.Integer serialises its int as the trailing
-- 4 bytes, so RIGHT(mobile, 4) is the number. Local data decodes cleanly to
-- 11-digit numbers (e.g. 01795584109), which is why the leading zero is restored
-- with LPAD -- storing these as an int dropped it.
--
-- The CASE guards the assumption: any row that is NOT a serialisation stream is
-- treated as plain text instead, so a database whose column was already repaired
-- by hand (or never corrupted) migrates without mangling its data.

-- ── outlet ────────────────────────────────────────────────────────────────────
ALTER TABLE outlet ADD COLUMN mobile_text VARCHAR(255) NULL;

UPDATE outlet
SET mobile_text = CASE
    WHEN mobile IS NULL THEN ''
    WHEN LEFT(HEX(mobile), 8) = 'ACED0005'
        THEN LPAD(CONV(HEX(RIGHT(mobile, 4)), 16, 10), 11, '0')
    ELSE CONVERT(mobile USING utf8mb4)
END;

UPDATE outlet SET mobile_text = '' WHERE mobile_text IS NULL;

ALTER TABLE outlet DROP COLUMN mobile;
ALTER TABLE outlet CHANGE COLUMN mobile_text mobile VARCHAR(255) NOT NULL;

-- ── warehouse ─────────────────────────────────────────────────────────────────
ALTER TABLE warehouse ADD COLUMN mobile_text VARCHAR(255) NULL;

UPDATE warehouse
SET mobile_text = CASE
    WHEN mobile IS NULL THEN ''
    WHEN LEFT(HEX(mobile), 8) = 'ACED0005'
        THEN LPAD(CONV(HEX(RIGHT(mobile, 4)), 16, 10), 11, '0')
    ELSE CONVERT(mobile USING utf8mb4)
END;

UPDATE warehouse SET mobile_text = '' WHERE mobile_text IS NULL;

ALTER TABLE warehouse DROP COLUMN mobile;
ALTER TABLE warehouse CHANGE COLUMN mobile_text mobile VARCHAR(255) NOT NULL;
