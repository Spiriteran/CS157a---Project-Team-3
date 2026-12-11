USE city_recreation;

-- TIME_SLOT end_time > start_time
-- should fail CHECK constraint
INSERT INTO CITY (name, state) VALUES ('Test City', 'CA');
INSERT INTO FACILITY (city_id, name) VALUES (1, 'Test Facility');
-- insert a valid test space for constraint tests
INSERT INTO SPACE (facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description)
VALUES (1, 'Constraint Test Court', 'Basketball Court', 0.00, TRUE, 10.00, 'Test space for constraint checks');
-- fail:
-- INSERT INTO TIME_SLOT (space_id, start_time, end_time) VALUES (1, '2026-10-10 10:00:00', '2026-10-10 09:00:00'); 

-- TIME_SLOT duplicate times (should be unique)
-- should fail UNIQUE constraint
INSERT INTO TIME_SLOT (space_id, start_time, end_time) VALUES (1, '2026-10-10 10:00:00', '2026-10-10 11:00:00');
-- fail:
-- INSERT INTO TIME_SLOT (space_id, start_time, end_time) VALUES (1, '2026-10-10 10:00:00', '2026-10-10 11:00:00'); 

-- SLOT_LOCK single active hold
-- should fail UNIQUE constraint
INSERT INTO USER (role_id, email, password_hash) VALUES (1, 'test@example.com', 'hash');
INSERT INTO SLOT_LOCK (user_id, slot_id, expires_at) VALUES (1, 1, '2026-10-10 10:05:00');
-- fail:
-- INSERT INTO SLOT_LOCK (user_id, slot_id, expires_at) VALUES (1, 1, '2026-10-10 10:10:00');

-- RESERVATION active_slot_id
-- can have multiple CANCELLED reservations for the same slot, but only one CONFIRMED
-- insert a first cancelled reservation on slot 13
INSERT INTO RESERVATION (slot_id, user_id, status)
VALUES (13, 2, 'CANCELLED');

-- insert a second cancelled reservation on the same slot to confirm multiple cancellations are allowed
INSERT INTO RESERVATION (slot_id, user_id, status)
VALUES (13, 3, 'CANCELLED');

-- insert one confirmed reservation on slot 13 alongside the cancelled rows
INSERT INTO RESERVATION (slot_id, user_id, status)
VALUES (13, 2, 'CONFIRMED');

-- capture the confirmed reservation id and create an event linked to it
SET @test_reservation_id = LAST_INSERT_ID();

INSERT INTO EVENT (reservation_id, title, description, visibility)
VALUES (@test_reservation_id, 'Constraint Check Event', 'Verifies unique reservation-to-event constraint', 'PUBLIC');

-- reject a second event on the same reservation (error 1062)
-- INSERT INTO EVENT (reservation_id, title, description, visibility)
-- VALUES (@test_reservation_id, 'Duplicate Constraint Check Event', 'Should fail on unique reservation_id', 'PUBLIC');
-- fail:
-- INSERT INTO RESERVATION (user_id, slot_id, status) VALUES (1, 13, 'CONFIRMED'); 

-- IMAGE exclusive belonging
-- should fail CHECK constraint (both non-null/null cases)
INSERT INTO RESERVATION (user_id, slot_id, status) VALUES (1, 2, 'CONFIRMED'); -- Need another slot first...
INSERT INTO COMMENT (event_id, user_id, body) VALUES (1, 1, 'Test Comment');

-- fail: both not null
-- INSERT INTO IMAGE (user_id, event_id, comment_id, file_path) VALUES (1, 1, 1, '/path'); 
-- fail: both null
-- INSERT INTO IMAGE (user_id, event_id, comment_id, file_path) VALUES (1, NULL, NULL, '/path'); 

-- reject a space with a negative access fee
-- INSERT INTO SPACE (facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description)
-- VALUES (1, 'Negative Access Fee Court', 'Basketball Court', -5.00, FALSE, 0.00, NULL);

-- reject a space with a negative reservation fee
-- INSERT INTO SPACE (facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description)
-- VALUES (1, 'Negative Reservation Fee Court', 'Basketball Court', 0.00, TRUE, -10.00, NULL);

-- reject a non-reservable space with a positive reservation fee
-- INSERT INTO SPACE (facility_id, name, space_type, access_fee, is_reservable, reservation_fee, description)
-- VALUES (1, 'Invalid Non-Reservable Fee Court', 'Basketball Court', 0.00, FALSE, 15.00, NULL);
