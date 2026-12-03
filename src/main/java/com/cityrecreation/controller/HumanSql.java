package com.cityrecreation.controller;

/**
 * Team-supplied SQL, round 4 (audit/answers/SQL_R4_SUPPLIED_20261203.sql, received 2026-12-03 13:40).
 * Each constant is the supplied statement copied verbatim by a script (line breaks kept, the final
 * semicolon dropped for JDBC). Authorship confirmation per statement is still pending (SQL_INTAKE_R4.md §3);
 * nothing here is recorded in audit/sql_authorship.json yet.
 */
final class HumanSql {
    private HumanSql() {}

    /** N-11, answer file line 372. */
    static final String SYSTEM_LOG_SQL =
            "SELECT sl.log_id,\n"
                    + "       sl.user_id,\n"
                    + "       u.email AS user_email,\n"
                    + "       sl.action,\n"
                    + "       sl.logged_at\n"
                    + "FROM SYSTEM_LOG sl\n"
                    + "LEFT JOIN USER u ON sl.user_id = u.user_id\n"
                    + "WHERE (? IS NULL OR sl.action LIKE CONCAT(?, '%'))\n"
                    + "  AND (? IS NULL OR sl.user_id = ?)\n"
                    + "ORDER BY sl.logged_at DESC, sl.log_id DESC\n"
                    + "LIMIT ?";

    /** N-07a, answer file line 333. */
    static final String CREATE_CITY_SQL =
            "INSERT INTO CITY (name, state)\n"
                    + "VALUES (?, ?)";

    /** N-07b, answer file line 337. */
    static final String UPDATE_CITY_SQL =
            "UPDATE CITY\n"
                    + "SET name = ?,\n"
                    + "    state = ?\n"
                    + "WHERE city_id = ?";

    /** N-07c, answer file line 343. */
    static final String SET_CITY_ACTIVE_SQL =
            "UPDATE CITY\n"
                    + "SET is_active = ?\n"
                    + "WHERE city_id = ?";

    /** N-07d, answer file line 348. */
    static final String LIST_CITIES_SQL =
            "SELECT city_id, name, state, is_active\n"
                    + "FROM CITY\n"
                    + "ORDER BY name ASC";

    /** N-08a, answer file line 353. */
    static final String UPDATE_FACILITY_SQL =
            "UPDATE FACILITY\n"
                    + "SET city_id = ?,\n"
                    + "    name = ?,\n"
                    + "    address = ?,\n"
                    + "    latitude = ?,\n"
                    + "    longitude = ?\n"
                    + "WHERE facility_id = ?";

    /** N-08b, answer file line 362. */
    static final String SET_FACILITY_ACTIVE_SQL =
            "UPDATE FACILITY\n"
                    + "SET is_active = ?\n"
                    + "WHERE facility_id = ?";

    /** N-09, answer file line 367. */
    static final String SET_SPACE_ACTIVE_SQL =
            "UPDATE SPACE\n"
                    + "SET is_active = ?\n"
                    + "WHERE space_id = ?";

    /** N-02, answer file line 302. */
    static final String SAVE_PHONE_SQL =
            "UPDATE USER\n"
                    + "SET phone_num = ?\n"
                    + "WHERE user_id = ?";

    /** N-04a, answer file line 182. */
    static final String EVENT_IMAGES_SQL =
            "SELECT image_id, user_id, file_path, image_type, img_size\n"
                    + "FROM IMAGE\n"
                    + "WHERE event_id = ?\n"
                    + "ORDER BY image_id ASC";

    /** N-04b, answer file line 188. */
    static final String COMMENT_IMAGES_SQL =
            "SELECT image_id, user_id, file_path, image_type, img_size\n"
                    + "FROM IMAGE\n"
                    + "WHERE comment_id = ?\n"
                    + "ORDER BY image_id ASC";

    /** N-01, answer file line 194. */
    static final String DELETE_EVENT_IMAGES_SQL =
            "DELETE FROM IMAGE\n"
                    + "WHERE event_id = ?";

    /** N-10, answer file line 216. */
    static final String ADMIN_DELETE_EVENT_SQL =
            "DELETE FROM EVENT\n"
                    + "WHERE event_id = ?";

    /** A-08, answer file SQL_R4b_SUPPLIED_20261203.sql line 16. */
    static final String LOCK_SPACE_SQL =
            "SELECT space_id\n"
                    + "FROM SPACE\n"
                    + "WHERE space_id = ?\n"
                    + "FOR UPDATE";

    /** E-01i, answer file SQL_R4b_SUPPLIED_20261203.sql line 22. */
    static final String INVITE_SQL =
            "INSERT IGNORE INTO EVENT_PARTICIPANT (user_id, event_id, joined_time, status)\n"
                    + "VALUES (?, ?, NOW(), 'INVITED')";

}
