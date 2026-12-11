"""Generates src/main/java/com/cityrecreation/sql/*Sql.java from the team's received SQL files.

Each constant is the received statement copied verbatim (line breaks kept); only the final ';' is
dropped for JDBC. The generator never edits statement text. Rerun after a new round is received:
    python3 audit/tools/gen_team_sql.py
Statements are located by (file, first line) as recorded in audit/SQL_INTAKE_R4.md.
"""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
RECV = ROOT / "sql" / "team" / "received"
OUT = ROOT / "src" / "main" / "java" / "com" / "cityrecreation" / "sql"
R4, R4B = "SQL_R4_SUPPLIED_20261203.sql", "SQL_R4b_SUPPLIED_20261203.sql"
R7 = "SQL_R7_SUPPLIED_20261208.sql"

# domain class -> [(contract id, constant name, file, first line, purpose)]
DOMAINS = {
    "AccountSql": ("Authentication and account management", [
        ("R-01", "SAVE_ELIGIBILITY", R4, 124, "save 2FA flag, billing address and payment stub"),
        ("N-02", "SAVE_PHONE", R4, 302, "save the user's phone number"),
        ("ACC-03", "FIND_BY_EMAIL", R7, 14, "look up an account by email for sign-in"),
        ("ACC-04", "FIND_BY_ID", R7, 30, "reload an account by user id"),
    ]),
    "ProfileSql": ("General user profile and preferences", [
        ("U-01", "READ_PROFILE", R4, 265, "read the signed-in user's profile and preferences"),
    ]),
    "FavoritesSql": ("Favorites", [
        ("PAY-02g", "LIST_FAVORITES", R7, 242, "list the user's favorite spaces with availability"),
    ]),
    "ReservationSql": ("Reservation workflow. Lock order in every booking transaction: USER row (R-02 rev 2), then RESERVATION (R-11, B-02), then TIME_SLOT (R-03)", [
        ("ACC-05", "READ_LOCK_ELIGIBILITY", R7, 46, "read and lock the user's booking eligibility and activation flag"),
        ("PAY-02f", "READ_LOCK_SLOT", R7, 227, "read and lock a slot with booking and fee details"),
        ("R-04", "SLOT_IS_RESERVED", R4, 28, "is the slot already reserved"),
        ("R-05", "OTHER_LIVE_HOLD", R4, 35, "does another user hold a live hold on the slot"),
        ("R-06", "CLEAR_OWN_OR_EXPIRED_HOLD", R4, 43, "clear the caller's own or an expired hold"),
        ("R-07", "CREATE_HOLD", R4, 48, "create a timed hold"),
        ("R-08", "OWN_LIVE_HOLD", R4, 52, "does the caller hold a live hold on the slot"),
        ("R-08a", "THIS_HOLD_IS_LIVE", R4B, 26, "is this specific hold (lock id, user, slot) still live"),
        ("R-09", "REMOVE_OWN_HOLD", R4, 60, "remove the caller's hold on a slot"),
        ("R-10", "SLOT_BACK_TO_AVAILABLE", R4, 65, "return a reserved slot to available"),
        ("R-11", "READ_LOCK_RESERVATION_FOR_CANCEL", R4, 71, "read and lock a confirmed reservation for cancellation"),
        ("B-01", "RESOLVE_HOLD", R4, 78, "resolve a hold id to its slot"),
        ("B-02", "READ_LOCK_RESERVATION_FOR_MOVE", R4, 85, "read and lock the caller's reservation before a move"),
        ("B-03", "MOVE_RESERVATION", R4, 95, "point a reservation at its new slot (only after B-02 in the same transaction)"),
        ("PAY-02e", "LIST_BOOKABLE_SLOTS", R7, 196, "list bookable slots of a reservable space"),
    ]),
    "AdminSql": ("Administration", [
        ("ACC-06", "LIST_USERS", R7, 58, "list users for the admin with activation flag"),
        ("A-02", "ADD_FACILITY", R4, 318, "add a facility"),
        ("A-04", "FIND_OVERLAPPING_SLOT", R4, 322, "find an overlapping slot (bind 2 = new end, 3 = new start)"),
        ("A-05", "ADD_SLOT", R4, 329, "add a slot"),
        ("A-06", "CHANGE_ROLE", R4, 198, "change a user's role"),
        ("A-07", "WRITE_LOG", R4, 131, "write a system-log entry"),
        ("A-08", "LOCK_SPACE", R4B, 16, "read and lock a space (serializes slot creation per space)"),
        ("N-07a", "CREATE_CITY", R4, 333, "create a city"),
        ("N-07b", "UPDATE_CITY", R4, 337, "rename a city"),
        ("N-07c", "SET_CITY_ACTIVE", R4, 343, "set a city's active flag"),
        ("N-07d", "LIST_CITIES", R4, 348, "list all cities for the admin"),
        ("N-08a", "UPDATE_FACILITY", R4, 353, "update a facility"),
        ("N-08b", "SET_FACILITY_ACTIVE", R4, 362, "set a facility's active flag"),
        ("N-09", "SET_SPACE_ACTIVE", R4, 367, "set a space's active flag"),
        ("N-10", "DELETE_EVENT", R4, 216, "delete an event without cancelling the reservation"),
        ("N-11", "READ_SYSTEM_LOG", R4, 372, "read the system log (1,2 = prefix, 3,4 = user id, 5 = limit)"),
        ("ACC-02", "SET_USER_ACTIVE", R7, 9, "set one user's activation flag"),
        ("CLK-01", "DB_NOW", R7, 70, "read the database clock"),
        ("ADM-01", "UPDATE_COMMENT_BODY", R7, 73, "edit a comment's text"),
        ("ADM-02", "CHANGE_EMAIL", R7, 78, "change a user's email and reset verification"),
    ]),
    "EventSql": ("Events, discussions and comments", [
        ("E-01", "SET_RSVP", R4, 137, "set or replace a user's RSVP (not for invitations: see E-01i)"),
        ("E-01i", "INVITE", R4B, 22, "invite without overwriting an existing RSVP (Java checks user and event exist first)"),
        ("E-02", "ADD_COMMENT", R4, 144, "add a comment"),
        ("E-03", "DELETE_OWN_COMMENT_IMAGES", R4, 148, "remove images of the caller's own comment"),
        ("E-04", "DELETE_OWN_COMMENT", R4, 155, "remove the caller's own comment"),
        ("E-05", "LIST_PARTICIPANTS", R4, 160, "list an event's participants"),
        ("E-06", "LIST_COMMENTS", R4, 170, "list an event's comments with authors"),
    ]),
    "SpaceSql": ("Spaces: public catalog and administration", [
        ("PAY-02a", "FIND_SPACE", R7, 116, "details of one active space"),
        ("PAY-02b", "LIST_ACTIVE_SPACES", R7, 136, "active space catalog"),
        ("PAY-02c", "MAP_SPACES_BASE", R7, 156, "map spaces; Java appends the city filter and ORDER BY"),
        ("PAY-02d", "SEARCH_BY_CITY_AND_TYPE", R7, 180, "facility search by city and type"),
        ("PAY-02h", "ADD_SPACE", R7, 261, "add a space"),
        ("PAY-02i", "UPDATE_SPACE", R7, 265, "update a space"),
        ("PAY-02j", "LIST_ALL_SPACES", R7, 275, "admin space list"),
    ]),
    "ImageSql": ("Images", [
        ("N-03", "ADD_IMAGE", R4, 222, "add an image row"),
        ("N-04a", "EVENT_IMAGES", R4, 182, "list images of an event"),
        ("N-04b", "COMMENT_IMAGES", R4, 188, "list images of a comment"),
        ("N-01", "DELETE_EVENT_IMAGES", R4, 194, "delete an event's own images"),
        ("N-05a", "LOCK_COUNT_EVENT_IMAGES", R4, 226, "count images of an event, serialized on the EVENT row (READ COMMITTED)"),
        ("N-05b", "LOCK_COUNT_COMMENT_IMAGES", R4, 236, "count images of a comment, serialized on the COMMENT row (READ COMMITTED)"),
        ("N-06", "DELETE_IMAGE", R4, 246, "delete one image row"),
        ("N-13", "READ_IMAGE", R4, 250, "read one image with its owning event"),
    ]),
}


def statement(fname, first):
    lines = (RECV / fname).read_text().splitlines()
    out = []
    for line in lines[first - 1:]:
        if fname == R7 and not line.strip():   # one R7 statement is meant to have no ';' (Java appends to it)
            break
        out.append(line)
        if line.rstrip().endswith(";"):
            break
    if not out[-1].rstrip().endswith(";") and fname != R7:
        raise SystemExit(f"{fname}:{first}: no terminating ';'")
    out[-1] = out[-1].rstrip().removesuffix(";")
    if not out[0].strip() or out[0].lstrip().startswith("--"):
        raise SystemExit(f"{fname}:{first}: line is not the first line of a statement")
    return out


def java_literal(lines):
    esc = [l.replace("\\", "\\\\").replace('"', '\\"') for l in lines]
    parts = [f'"{l}\\n"' for l in esc[:-1]] + [f'"{esc[-1]}"']
    return "\n                    + ".join(parts)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for cls, (title, items) in DOMAINS.items():
        body = []
        for cid, name, fname, first, purpose in items:
            body.append(f"    /** {cid}: {purpose}. Received {fname}:{first}. */\n"
                        f"    public static final String {name} =\n            {java_literal(statement(fname, first))};\n")
        (OUT / f"{cls}.java").write_text(
            "package com.cityrecreation.sql;\n\n"
            "/**\n"
            f" * {title}: team-supplied SQL.\n"
            " *\n"
            " * GENERATED by audit/tools/gen_team_sql.py from sql/team/received/*.sql. Do not edit by hand:\n"
            " * each statement is copied verbatim (line breaks kept, final ';' dropped). Authorship confirmation\n"
            " * per statement is tracked in audit/sql_authorship.json (filled in by the team).\n"
            " */\n"
            f"public final class {cls} {{\n    private {cls}() {{}}\n\n" + "\n".join(body) + "}\n")
        print(cls, len(items))


if __name__ == "__main__":
    main()
