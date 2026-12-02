# Database

PeopleDesk uses a **new** MySQL 8 database called `peopledesk`. Nothing here touches any older database.

| File | Purpose |
|---|---|
| `migration/V1__init_schema.sql` | The complete schema plus starting configuration (5 departments, leave entitlements, default settings). Applied automatically by Flyway on first start. |
| `peopledesk_full_schema.sql` | The same schema as one script, for people who prefer creating the database by hand (instructions are in the file header). Not needed for the normal run. |
| `00_inspect_schema.sql` | Read-only queries to confirm the schema after the first start. |
| `backup_and_restore.md` | How to back up and restore. |

## How migrations work
* Flyway runs on every start and applies any `V<number>__name.sql` file it has not applied before.
* **Never edit a migration that has been applied.** To change the schema, add `V2__describe_change.sql`.
* Hibernate is set to `validate`: if the Java entities and the schema disagree, the app refuses to start instead of changing your data.
* The SQL files live here and are copied onto the classpath at build time (see `pom.xml`).

## First run
1. Install MySQL 8 and make sure the user in `DB_USERNAME` may create databases (the app creates `peopledesk` if missing), or create it yourself:
   `CREATE DATABASE peopledesk CHARACTER SET utf8mb4;`
2. Start the app. Flyway creates all tables.
