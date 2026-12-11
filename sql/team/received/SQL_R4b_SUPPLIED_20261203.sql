-- Supplied by the team in chat on 2026-12-03 about 14:06 PST in answer to SQL_CONTRACTS_MISSING_R4.md. Recorded verbatim.
-- Only this header was added. Order: R-02 rev 2, A-08, E-01i, R-08a. Dispositions are in audit/SQL_INTAKE_R4.md section 5.

-- read and lock user eligibility
SELECT r.role_name,
       u.email_verified,
       u.twofa_enabled,
       u.billing_address,
       u.payment_method_stub
FROM USER u
JOIN ROLE r ON u.role_id = r.role_id
WHERE u.user_id = ?
FOR UPDATE OF u;

-- read and lock a space
SELECT space_id
FROM SPACE
WHERE space_id = ?
FOR UPDATE;

-- invite a user to an event without overwriting an existing RSVP
INSERT IGNORE INTO EVENT_PARTICIPANT (user_id, event_id, joined_time, status)
VALUES (?, ?, NOW(), 'INVITED');

-- verify that the caller holds a specific live hold on the slot
SELECT 1
FROM SLOT_LOCK
WHERE lock_id = ?
  AND user_id = ?
  AND slot_id = ?
  AND expires_at > NOW()
LIMIT 1;
